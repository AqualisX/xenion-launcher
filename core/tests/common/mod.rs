#![allow(dead_code)]
//! เซิร์ฟเวอร์ HTTP จำลองในเครื่องสำหรับทดสอบ

use std::collections::HashMap;
use std::io::{Cursor, Write};
use std::sync::atomic::{AtomicUsize, Ordering};
use std::sync::Arc;
use std::thread;

pub struct TestServer {
    pub base: String,
    pub gets: Arc<AtomicUsize>,
    pub heads: Arc<AtomicUsize>,
}

pub struct Route {
    pub body: Vec<u8>,
    /// ถ้าตั้งไว้ HEAD จะตอบ Content-Length ค่านี้ (จำลองไฟล์ใหญ่)
    pub head_len: Option<usize>,
    /// ตอบ HTTP 500 กับ GET ครั้งแรก ๆ จำนวนนี้ (จำลองเครือข่ายสะดุด)
    pub fail_first: usize,
}

pub fn serve(routes: HashMap<String, Route>) -> TestServer {
    serve_with(|_| routes)
}

/// เหมือน serve แต่สร้าง route หลังรู้ที่อยู่ของเซิร์ฟเวอร์ (สำหรับข้อมูลที่ลิงก์กลับมาหาตัวเอง)
pub fn serve_with(make: impl FnOnce(&str) -> HashMap<String, Route>) -> TestServer {
    let server = tiny_http::Server::http("127.0.0.1:0").expect("bind");
    let port = server.server_addr().to_ip().unwrap().port();
    let routes = make(&format!("http://127.0.0.1:{port}"));
    let gets = Arc::new(AtomicUsize::new(0));
    let heads = Arc::new(AtomicUsize::new(0));
    let (g, h) = (gets.clone(), heads.clone());
    let fail_counts: HashMap<String, AtomicUsize> =
        routes.keys().map(|k| (k.clone(), AtomicUsize::new(0))).collect();
    thread::spawn(move || {
        for req in server.incoming_requests() {
            let path = req.url().to_string();
            let is_head = req.method() == &tiny_http::Method::Head;
            match routes.get(&path) {
                Some(r) => {
                    if is_head {
                        h.fetch_add(1, Ordering::SeqCst);
                        let len = r.head_len.unwrap_or(r.body.len());
                        let resp = tiny_http::Response::new(
                            tiny_http::StatusCode(200),
                            vec![],
                            std::io::empty(),
                            Some(len),
                            None,
                        );
                        let _ = req.respond(resp);
                    } else {
                        g.fetch_add(1, Ordering::SeqCst);
                        let seen = fail_counts[&path].fetch_add(1, Ordering::SeqCst);
                        if seen < r.fail_first {
                            let _ = req.respond(tiny_http::Response::empty(500));
                            continue;
                        }
                        let _ = req.respond(tiny_http::Response::from_data(r.body.clone()));
                    }
                }
                None => {
                    let _ = req.respond(tiny_http::Response::empty(404));
                }
            }
        }
    });
    TestServer { base: format!("http://127.0.0.1:{port}"), gets, heads }
}

/// สร้าง .tar.xz ในหน่วยความจำจากรายการ (พาธ, เนื้อหา)
pub fn tar_xz(files: &[(&str, &[u8])]) -> Vec<u8> {
    let mut tar_bytes = Vec::new();
    {
        let mut b = tar::Builder::new(&mut tar_bytes);
        for (path, data) in files {
            let mut header = tar::Header::new_gnu();
            // เขียนชื่อดิบ ๆ เพื่อให้ทดสอบพาธอันตรายอย่าง ../evil ได้
            let name = path.as_bytes();
            header.as_mut_bytes()[..name.len()].copy_from_slice(name);
            header.set_size(data.len() as u64);
            header.set_mode(0o755);
            header.set_cksum();
            b.append(&header, Cursor::new(data)).unwrap();
        }
        b.finish().unwrap();
    }
    let mut enc = xz2::write::XzEncoder::new(Vec::new(), 1);
    enc.write_all(&tar_bytes).unwrap();
    enc.finish().unwrap()
}

/// มีรายการชื่อดิบนี้ใน .tar.xz หรือไม่ (ใช้ยืนยันว่าเทสต์พาธอันตรายมีของอันตรายอยู่จริง)
pub fn archive_has_raw_entry(archive: &[u8], name: &str) -> bool {
    let dec = xz2::read::XzDecoder::new(Cursor::new(archive.to_vec()));
    let mut ar = tar::Archive::new(dec);
    ar.entries()
        .unwrap()
        .filter_map(|e| e.ok())
        .any(|e| e.header().path_bytes().as_ref() == name.as_bytes())
}
