mod common;

use common::{serve, Route};
use std::collections::HashMap;
use std::sync::atomic::Ordering;
use xenion_core::mojang::fetch_version_list;
use xenion_core::CoreError;

const MANIFEST: &str = r#"{"versions":[{"id":"26.3","type":"release","url":"x","sha1":"y"}]}"#;

fn manifest_route(fail_first: usize) -> HashMap<String, Route> {
    let mut m = HashMap::new();
    m.insert("/manifest.json".to_string(), Route { body: MANIFEST.as_bytes().to_vec(), head_len: None, fail_first });
    m
}

/// A wobbly network (the server answers 500 twice) must not show an error: it is tried again.
#[test]
fn the_version_list_is_tried_again_after_a_hiccup() {
    let s = serve(manifest_route(2));
    let list = fetch_version_list(&format!("{}/manifest.json", s.base)).expect("third try works");
    assert_eq!(list, vec![("26.3".to_string(), "release".to_string())]);
    assert_eq!(s.gets.load(Ordering::SeqCst), 3);
}

/// A page that isn't there (404) is not tried again: it will not appear by waiting.
#[test]
fn a_missing_page_is_not_retried() {
    let s = serve(manifest_route(0));
    let err = fetch_version_list(&format!("{}/nope.json", s.base)).unwrap_err();
    assert!(matches!(err, CoreError::Network(ref d) if d.contains("404")), "{err}");
    assert_eq!(s.gets.load(Ordering::SeqCst), 0); // the manifest route was never asked, the 404 path was
}

/// The message must say WHY (connection refused, DNS, certificate…), not only "error sending request".
#[test]
fn the_error_tells_the_real_cause() {
    let err = fetch_version_list("http://127.0.0.1:1/manifest.json").unwrap_err();
    let CoreError::Network(d) = err else { panic!("expected a network error") };
    assert!(d.contains("error sending request"), "{d}");
    let lower = d.to_lowercase();
    assert!(lower.contains("refused") || lower.contains("connect"), "cause is missing: {d}");
}
