package com.example.congluong.domain.rust

/**
 * Compiled when `-PenableRustCore=false` (default in AI Studio builds).
 * Keeps zero JNA/native dependencies and transparently selects KotlinCalculationEngine.
 */
object RustEngineProvider {
  fun createOrNull(): CalculationEngine? = null
}
