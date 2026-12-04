//! Xenion core — งานจัดการทั้งหมดของ launcher (เขียนด้วย Rust)

pub mod auth;
pub mod error;
pub mod exit;
pub mod fabric;
pub mod guard;
pub mod jre;
pub mod launch;
pub mod memory;
pub mod mojang;
mod jni_bridge;

pub use error::CoreError;

pub fn core_version() -> &'static str {
    env!("CARGO_PKG_VERSION")
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn core_version_is_semver() {
        assert!(core_version().split('.').count() == 3);
    }

    #[test]
    fn core_error_messages_are_thai() {
        let msg = format!("{}", CoreError::Corrupt("x".into()));
        assert!(msg.chars().any(|c| ('\u{0E00}'..='\u{0E7F}').contains(&c)));
    }
}
