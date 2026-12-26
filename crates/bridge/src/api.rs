//! Generated bindings of the Pumpkin native plugin interface.
#![allow(clippy::all, dead_code, unused)]
wit_bindgen::generate!({ path: "wit", world: "plugin", sync: true, pub_export_macro: true });

mod runtime {
    use core::ptr::NonNull;
    struct Ctx(*mut ());
    unsafe impl Send for Ctx {}
    unsafe impl Sync for Ctx {}

    #[unsafe(export_name = "__pumpkin_native_wit_cabi_realloc")]
    unsafe extern "C" fn realloc(old: *mut u8, old_len: usize, align: usize, new_len: usize) -> *mut u8 {
        unsafe { wit_bindgen::rt::cabi_realloc(old, old_len, align, new_len) }
    }

    #[unsafe(export_name = "__pumpkin_native_wit_set_import_resolver")]
    unsafe extern "C" fn set_import_resolver(
        resolver: unsafe extern "C" fn(*mut (), *const u8, usize, *const u8, usize) -> *mut (),
        ctx: *mut (),
    ) {
        let ctx = Ctx(ctx);
        unsafe {
            wit_bindgen::rt::register_import_resolver(move |module, name| {
                let ctx = &ctx;
                NonNull::new(resolver(ctx.0, module.as_ptr(), module.len(), name.as_ptr(), name.len()))
            });
        }
    }
}
