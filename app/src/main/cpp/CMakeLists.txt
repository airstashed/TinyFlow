cmake_minimum_required(VERSION 3.22.1)
project("tinyflow_jni" C)

set(TINYASR_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/tinyasr")

add_library(tinyasr_static STATIC IMPORTED)
set_target_properties(tinyasr_static PROPERTIES
    IMPORTED_LOCATION "${TINYASR_ROOT}/libs/${ANDROID_ABI}/libtinyasr.a"
    INTERFACE_INCLUDE_DIRECTORIES "${TINYASR_ROOT}/include"
)

add_library(tinyflow_jni SHARED
    tinyasr_jni.c
)

target_include_directories(tinyflow_jni PRIVATE
    "${TINYASR_ROOT}/include"
)

target_compile_options(tinyflow_jni PRIVATE
    -O2
    -Wall
    -Wextra
    -Wno-unused-parameter
)

# 16 KB page-size alignment for Android 15+ devices
target_link_options(tinyflow_jni PRIVATE
    -Wl,-z,max-page-size=16384
    -Wl,--exclude-libs,libtinyasr.a
)

find_library(log-lib log)

target_link_libraries(tinyflow_jni
    tinyasr_static
    ${log-lib}
    m
    dl
)
