cmake_minimum_required(VERSION 3.22.1)

project("deeponion_native" LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

add_library(
    deeponion_native
    SHARED
    onion_crypto.cpp
    socks5_relay.cpp
    jni_bridge.cpp
)

target_compile_options(
    deeponion_native
    PRIVATE
    -O2
    -Wall
    -Wextra
    -Wno-unused-parameter
)

find_library(log-lib log)

target_link_libraries(
    deeponion_native
    ${log-lib}
)
