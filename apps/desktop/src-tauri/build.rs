fn main() {
    println!("cargo:rerun-if-env-changed=SOLIS_BUILD_NUMBER");
    println!("cargo:rerun-if-env-changed=GITHUB_RUN_NUMBER");

    let pkg_ver = std::env::var("CARGO_PKG_VERSION").unwrap_or_else(|_| "0.1.0".to_string());
    let resolved = std::env::var("SOLIS_BUILD_NUMBER")
        .ok()
        .filter(|s| !s.trim().is_empty())
        .or_else(|| {
            std::env::var("GITHUB_RUN_NUMBER")
                .ok()
                .filter(|s| !s.trim().is_empty())
        })
        .map(|num| format!("0.1.{}", num.trim()))
        .unwrap_or_else(|| {
            if pkg_ver != "0.1.0" {
                pkg_ver
            } else {
                std::process::Command::new("git")
                    .args(["rev-list", "--count", "HEAD"])
                    .output()
                    .ok()
                    .filter(|o| o.status.success())
                    .and_then(|o| String::from_utf8(o.stdout).ok())
                    .map(|s| s.trim().to_string())
                    .filter(|s| !s.is_empty() && s.chars().all(|c| c.is_ascii_digit()))
                    .map(|n| format!("0.1.{n}"))
                    .unwrap_or(pkg_ver)
            }
        });

    println!("cargo:rustc-env=SOLIS_APP_VERSION={resolved}");
    tauri_build::build()
}
