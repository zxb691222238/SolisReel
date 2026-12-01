pub mod cms;
pub mod models;
pub mod quark;
pub mod relay;
pub mod store;

pub use models::*;
pub use relay::RelayServer;
pub use store::LocalStore;

use anyhow::Result;
use reqwest::Client;
use std::path::Path;
use std::sync::Arc;
use std::time::Duration;

/// SolisReel 共享核心上下文（纯 Rust，不绑定桌面框架，便于未来编译为 Android JNI `.so`）
pub struct SolisCore {
    pub client: Client,
    pub store: Arc<LocalStore>,
    pub relay: Arc<RelayServer>,
}

impl SolisCore {
    pub async fn init(store_path: impl AsRef<Path>) -> Result<Self> {
        let client = Client::builder()
            .pool_max_idle_per_host(8)
            .connect_timeout(Duration::from_secs(8))
            .build()?;
        let store = Arc::new(LocalStore::load_or_init(store_path).await?);
        let relay = Arc::new(RelayServer::start(client.clone()).await?);
        Ok(Self {
            client,
            store,
            relay,
        })
    }
}
