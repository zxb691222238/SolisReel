use std::collections::HashMap;
use std::net::TcpListener;
use std::path::{Path, PathBuf};
use std::process::Stdio;
use std::sync::Arc;
use std::time::Duration;

use anyhow::{anyhow, Context, Result};
use reqwest::Client;
use solis_core::{AppLogBuffer, SpiderRuntimeManager};
use tokio::io::{AsyncBufReadExt, BufReader};
use tokio::process::{Child, Command};
use tokio::sync::Mutex;

const JS_BRIDGE_SCRIPT: &str = include_str!("../../../../runtimes/js/spider-js-bridge.mjs");
const PY_BRIDGE_SCRIPT: &str = include_str!("../../../../runtimes/python/spider_py_bridge.py");

pub struct RuntimeHost {
    children: Mutex<HashMap<String, Child>>,
    logs: Arc<AppLogBuffer>,
}

impl RuntimeHost {
    pub fn new(logs: Arc<AppLogBuffer>) -> Self {
        Self {
            children: Mutex::new(HashMap::new()),
            logs,
        }
    }

    pub fn ensure_bridge_scripts(&self, runtimes_dir: &Path) -> Result<()> {
        let js_dir = runtimes_dir.join("js");
        std::fs::create_dir_all(&js_dir).context("create runtimes/js dir")?;
        std::fs::write(js_dir.join("spider-js-bridge.mjs"), JS_BRIDGE_SCRIPT)
            .context("write spider-js-bridge.mjs")?;

        let py_dir = runtimes_dir.join("python");
        std::fs::create_dir_all(&py_dir).context("create runtimes/python dir")?;
        std::fs::write(py_dir.join("spider_py_bridge.py"), PY_BRIDGE_SCRIPT)
            .context("write spider_py_bridge.py")?;

        Ok(())
    }

    pub async fn start_runtime(
        &self,
        kind: &str,
        spider: &SpiderRuntimeManager,
        client: &Client,
    ) -> Result<String> {
        let runtimes_dir = spider.runtimes_dir();
        self.ensure_bridge_scripts(&runtimes_dir)?;

        {
            let mut guard = self.children.lock().await;
            if let Some(mut existing) = guard.remove(kind) {
                let _ = existing.kill().await;
                let _ = existing.wait().await;
            }
        }

        let port = allocate_local_port()?;
        let base_url = format!("{}://{}:{}", "http", "127.0.0.1", port);
        let executable = find_runtime_executable(kind, &runtimes_dir)?;

        let mut cmd = Command::new(&executable);
        match kind {
            "jvm" | "java" => {
                let jar_path = runtimes_dir.join("java").join("spider-jvm-bridge.jar");
                cmd.arg("-jar")
                    .arg(jar_path)
                    .arg("--port")
                    .arg(port.to_string());
            }
            "js" => {
                let script_path = runtimes_dir.join("js").join("spider-js-bridge.mjs");
                cmd.arg(script_path)
                    .arg("--port")
                    .arg(port.to_string());
            }
            "python" => {
                let script_path = runtimes_dir.join("python").join("spider_py_bridge.py");
                cmd.arg(script_path)
                    .arg("--port")
                    .arg(port.to_string());
            }
            other => return Err(anyhow!("unsupported bridge runtime kind: {other}")),
        }

        cmd.stdout(Stdio::piped())
            .stderr(Stdio::piped())
            .kill_on_drop(true);

        let mut child = cmd
            .spawn()
            .with_context(|| format!("spawn {kind} bridge using {}", executable.display()))?;

        if let Some(stdout) = child.stdout.take() {
            let logs = Arc::clone(&self.logs);
            let scope = format!("bridge:{kind}");
            tokio::spawn(async move {
                let mut lines = BufReader::new(stdout).lines();
                while let Ok(Some(line)) = lines.next_line().await {
                    logs.push("info", &scope, line);
                }
            });
        }

        if let Some(stderr) = child.stderr.take() {
            let logs = Arc::clone(&self.logs);
            let scope = format!("bridge:{kind}");
            tokio::spawn(async move {
                let mut lines = BufReader::new(stderr).lines();
                while let Ok(Some(line)) = lines.next_line().await {
                    logs.push("warn", &scope, line);
                }
            });
        }

        let health_url = format!("{base_url}/health");
        let mut ready = false;
        for _ in 0..50 {
            if let Ok(resp) = client.get(&health_url).send().await {
                if resp.status().is_success() {
                    ready = true;
                    break;
                }
            }
            tokio::time::sleep(Duration::from_millis(100)).await;
        }

        if !ready {
            let _ = child.kill().await;
            let _ = child.wait().await;
            return Err(anyhow!("{kind} bridge failed health check at {health_url}"));
        }

        spider.register_bridge(kind, base_url.clone()).await;
        self.children.lock().await.insert(kind.to_string(), child);
        self.logs
            .push("info", "runtime_host", format!("started {kind} bridge at {base_url}"));

        Ok(base_url)
    }

    pub async fn stop_runtime(&self, kind: &str, spider: &SpiderRuntimeManager) -> Result<()> {
        if let Some(mut child) = self.children.lock().await.remove(kind) {
            let _ = child.kill().await;
            let _ = child.wait().await;
        }
        spider.unregister_bridge(kind).await;
        self.logs
            .push("info", "runtime_host", format!("stopped {kind} bridge"));
        Ok(())
    }
}

fn allocate_local_port() -> Result<u16> {
    let listener = TcpListener::bind("127.0.0.1:0").context("bind ephemeral local port")?;
    let port = listener.local_addr()?.port();
    drop(listener);
    Ok(port)
}

fn find_runtime_executable(kind: &str, runtimes_dir: &Path) -> Result<PathBuf> {
    let (portable_candidates, system_candidates): (Vec<PathBuf>, &[&str]) = match kind {
        "jvm" | "java" => (
            vec![
                runtimes_dir.join("java").join("bin").join("java.exe"),
                runtimes_dir.join("java").join("bin").join("java"),
                runtimes_dir.join("jvm").join("bin").join("java.exe"),
                runtimes_dir.join("jvm").join("bin").join("java"),
            ],
            &["java"],
        ),
        "js" => (
            vec![
                runtimes_dir.join("js").join("node.exe"),
                runtimes_dir.join("js").join("bin").join("node"),
                runtimes_dir.join("node").join("node.exe"),
                runtimes_dir.join("node").join("bin").join("node"),
            ],
            &["node"],
        ),
        "python" => (
            vec![
                runtimes_dir.join("python").join("python.exe"),
                runtimes_dir.join("python").join("bin").join("python3"),
                runtimes_dir.join("python").join("bin").join("python"),
            ],
            &["python", "python3"],
        ),
        other => return Err(anyhow!("unsupported bridge runtime kind: {other}")),
    };

    for candidate in portable_candidates {
        if candidate.is_file() {
            return Ok(candidate);
        }
    }

    for name in system_candidates {
        if let Some(found) = find_in_path(name) {
            return Ok(found);
        }
    }

    Err(anyhow!("could not locate executable for {kind} bridge"))
}

fn find_in_path(bin_name: &str) -> Option<PathBuf> {
    let path_var = std::env::var_os("PATH")?;
    for dir in std::env::split_paths(&path_var) {
        let candidate = dir.join(bin_name);
        if candidate.is_file() {
            return Some(candidate);
        }
        #[cfg(windows)]
        {
            let exe_candidate = dir.join(format!("{bin_name}.exe"));
            if exe_candidate.is_file() {
                return Some(exe_candidate);
            }
        }
    }
    None
}
