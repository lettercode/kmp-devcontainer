use std::ffi::c_void;

#[no_mangle]
pub extern "system" fn Java_smoke_Rust_add(
    _env: *mut c_void,
    _instance: *mut c_void,
    left: i32,
    right: i32,
) -> i32 {
    left + right
}
