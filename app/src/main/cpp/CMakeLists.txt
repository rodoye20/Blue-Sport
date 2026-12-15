cmake_minimum_required(VERSION 3.18)
project("native-lib" LANGUAGES CXX)

add_library(native-lib SHARED native-lib.cpp)

target_compile_features(native-lib PRIVATE cxx_std_17)

target_compile_options(native-lib PRIVATE
    -fstack-protector-all
    -D_FORTIFY_SOURCE=2
    -fvisibility=hidden
    -Oz
)

target_link_options(native-lib PRIVATE
    -Wl,-z,relro,-z,now
    -Wl,-z,noexecstack
    -Wl,--strip-all
)