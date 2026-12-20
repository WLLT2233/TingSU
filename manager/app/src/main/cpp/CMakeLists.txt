
# For more information about using CMake with Android Studio, read the
# documentation: https://d.android.com/studio/projects/add-native-code.html

# Sets the minimum version of CMake required to build the native library.
cmake_minimum_required(VERSION 3.18.1)

project("kernelsu")

find_package(cxx REQUIRED CONFIG)
link_libraries(cxx::cxx)

add_library(kernelsu
        SHARED
        jni.cc
        ksu.cc
        )

# Git on Windows may check out the uapi symlink as a text file.
target_include_directories(kernelsu PRIVATE . "${CMAKE_CURRENT_SOURCE_DIR}/../../../../..")

find_library(log-lib log)

target_link_libraries(kernelsu ${log-lib})

add_library(adbroot SHARED adbroot.cc)
target_link_libraries(adbroot ${log-lib})

find_package(boringssl REQUIRED CONFIG)
add_library(tingbridge_pairing SHARED tingbridge/adb_pairing.cpp)
target_link_libraries(tingbridge_pairing boringssl::crypto_static ${log-lib})

# Like Shizuku's starter, package this PIE executable inside the APK as a .so.
add_executable(libtingbridge_starter.so tingbridge/starter.c)
set_target_properties(libtingbridge_starter.so PROPERTIES
    RUNTIME_OUTPUT_DIRECTORY "${CMAKE_LIBRARY_OUTPUT_DIRECTORY}")
