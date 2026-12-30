cmake_minimum_required(VERSION 3.18)
project(shardy_espeak_jni C)

# Path to extracted espeak-ng 1.52.0 source tree
if(NOT DEFINED ESPEAK_SRC_DIR)
    message(FATAL_ERROR "Pass -DESPEAK_SRC_DIR=/path/to/espeak-ng-1.52.0")
endif()

set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(USE_ASYNC OFF CACHE BOOL "" FORCE)
set(USE_MBROLA OFF CACHE BOOL "" FORCE)
set(USE_LIBSONIC OFF CACHE BOOL "" FORCE)
set(USE_LIBPCAUDIO OFF CACHE BOOL "" FORCE)
set(USE_KLATT OFF CACHE BOOL "" FORCE)
set(USE_SPEECHPLAYER OFF CACHE BOOL "" FORCE)
set(ENABLE_TESTS OFF CACHE BOOL "" FORCE)
set(COMPILE_INTONATIONS OFF CACHE BOOL "" FORCE)

add_subdirectory(${ESPEAK_SRC_DIR} ${CMAKE_BINARY_DIR}/espeak_ng EXCLUDE_FROM_ALL)

add_library(shardy_espeak_jni SHARED shardy_espeak_jni.c)
target_include_directories(shardy_espeak_jni PRIVATE ${ESPEAK_SRC_DIR}/src/include)
target_link_libraries(shardy_espeak_jni PRIVATE espeak-ng m log)
target_link_options(shardy_espeak_jni PRIVATE "-Wl,-z,max-page-size=16384")
