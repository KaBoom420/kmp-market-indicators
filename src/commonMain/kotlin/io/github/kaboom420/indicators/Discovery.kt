package io.github.kaboom420.indicators

/**
 * Public no-argument service provider for automatic discovery on JVM and Android.
 * On iOS and WebAssembly pass [Studies] directly to the host.
 */
public class BuiltInStudies : StudyLibrary by Studies
