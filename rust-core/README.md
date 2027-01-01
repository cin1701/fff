# Chấm Công — Lõi tính toán bằng Rust (`congluong_core`)

Crate Rust này tách phần tính toán thuần của ứng dụng **Chấm Công** (không phụ thuộc UI/Android SDK) và kết nối với Kotlin bằng **UniFFI 0.33.0**.

## Lộ trình học Rust qua các module

1. **Chặng 1 — `src/tax.rs`**: Thuế TNCN 5 bậc 2026 (`struct`, `const`, `i64`, `f64`, vòng lặp, `#[test]`).
2. **Chặng 2 — `src/models.rs`, `src/lunar.rs`, `src/holidays.rs`**: Âm lịch Việt Nam (UTC+7), lịch ngày lễ & nghỉ bù Chủ nhật (`enum`, `Option<T>`, lượng giác `f64`, `BTreeMap`).
3. **Chặng 3 — `src/labor_rights.rs`**: Các công thức thử việc ≥ 85%, BHXH `10,5% | 21,5%`, phép năm, trợ cấp thôi việc, thất nghiệp, thai sản.
4. **Chặng 4 — `src/formatters.rs`, `src/payroll.rs`, `src/stats.rs`, `src/payslip_table.rs`**: Tính phiếu lương đầy đủ, thống kê tháng & mô hình bảng lương 3 cột (`Đủ 26 công`).

## Lệnh tự chạy trên máy cá nhân (khi đã cài Rust)

```bash
# Chạy toàn bộ unit test Rust (kiểm thử đối chiếu với Kotlin)
cargo test --manifest-path rust-core/Cargo.toml

# Cài target Android và cargo-ndk
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk

# Biên dịch .so chuẩn 16 KB page size cho Android 15+ (chạy từ thư mục rust-core)
(cd rust-core && RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384" \
  cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 \
  -o ../app/build/generated/uniffi/jniLibs \
  build --release)

# Sinh mã Kotlin UniFFI (dùng bản debug chưa strip để giữ đủ metadata, tự đọc uniffi.toml)
(cd rust-core && cargo build --lib && cargo run --features uniffi/cli --bin uniffi-bindgen -- generate \
  --library target/debug/libcongluong_core.so \
  --language kotlin \
  --out-dir ../app/build/generated/uniffi/kotlin)

# Build APK có lõi Rust thật
./gradlew :app:assembleDebug -PenableRustCore=true
```
