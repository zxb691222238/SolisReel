use std::collections::VecDeque;
use std::path::{Path, PathBuf};
use std::sync::Mutex;

use chrono::Local;

const MAX_LOG_LINES: usize = 3000;

pub struct AppLogBuffer {
    lines: Mutex<VecDeque<String>>,
}

impl AppLogBuffer {
    pub fn new() -> Self {
        Self {
            lines: Mutex::new(VecDeque::with_capacity(256)),
        }
    }

    pub fn push(&self, level: &str, scope: &str, msg: impl AsRef<str>) {
        let ts = Local::now().format("%Y-%m-%d %H:%M:%S");
        let entry = format!("[{}] [{}] [{}] {}", ts, level, scope, msg.as_ref());
        if let Ok(mut guard) = self.lines.lock() {
            if guard.len() >= MAX_LOG_LINES {
                guard.pop_front();
            }
            guard.push_back(entry);
        }
    }

    pub fn dump_text(&self) -> String {
        if let Ok(guard) = self.lines.lock() {
            guard.iter().cloned().collect::<Vec<_>>().join("\n")
        } else {
            String::new()
        }
    }

    pub fn line_count(&self) -> usize {
        self.lines.lock().map(|g| g.len()).unwrap_or(0)
    }

    pub fn clear(&self) {
        if let Ok(mut guard) = self.lines.lock() {
            guard.clear();
        }
    }

    pub fn export_to_dir(&self, dir: &Path) -> anyhow::Result<(PathBuf, usize, String)> {
        std::fs::create_dir_all(dir)?;
        let (count, text) = if let Ok(guard) = self.lines.lock() {
            let count = guard.len();
            let text = guard.iter().cloned().collect::<Vec<_>>().join("\n");
            (count, text)
        } else {
            (0, String::new())
        };
        let filename = format!("SolisReel-log-{}.log", Local::now().format("%Y%m%d-%H%M%S"));
        let path = dir.join(filename);
        std::fs::write(&path, &text)?;
        Ok((path, count, text))
    }
}

impl Default for AppLogBuffer {
    fn default() -> Self {
        Self::new()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_log_buffer_push_and_export() {
        let buf = AppLogBuffer::default();
        assert_eq!(buf.line_count(), 0);

        for i in 0..3005 {
            buf.push("INFO", "test", format!("line {}", i));
        }
        assert_eq!(buf.line_count(), MAX_LOG_LINES);

        let dumped = buf.dump_text();
        assert!(!dumped.contains("] [INFO] [test] line 0\n"));
        assert!(dumped.contains("] [INFO] [test] line 3004"));

        let dir = std::env::temp_dir().join(format!("solis_log_test_{}", uuid::Uuid::new_v4()));
        let (path, count, text) = buf.export_to_dir(&dir).expect("export_to_dir failed");
        assert_eq!(count, MAX_LOG_LINES);
        assert!(path.exists());
        assert_eq!(std::fs::read_to_string(&path).unwrap(), text);

        buf.clear();
        assert_eq!(buf.line_count(), 0);

        let _ = std::fs::remove_dir_all(&dir);
    }
}
