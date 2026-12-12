cmake_minimum_required(VERSION 3.22.1)
project(pocketcode_pty CXX)

add_library(pty SHARED pty.cpp)

# 16 KiB page alignment — wymagane na urządzeniach z 16 KiB stronami (Android 15+)
target_link_options(pty PRIVATE "-Wl,-z,max-page-size=16384")

find_library(log-lib log)
target_link_libraries(pty ${log-lib})
