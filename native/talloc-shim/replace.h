/* Minimal stand-in for Samba's libreplace: bionic already provides everything talloc needs. */
#pragma once
#include <errno.h>
#include <limits.h>
#include <stdarg.h>
#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/param.h>
#include <sys/types.h>
#include <unistd.h>
#define HAVE_SYS_AUXV_H 1
#define HAVE_GETAUXVAL 1
#define HAVE_INTPTR_T 1
#define HAVE_VA_COPY 1
#define HAVE_CONSTRUCTOR_ATTRIBUTE 1
#define TALLOC_BUILD_VERSION_MAJOR 2
#define TALLOC_BUILD_VERSION_MINOR 6
#define TALLOC_BUILD_VERSION_RELEASE 0
#ifndef MIN
#define MIN(a,b) ((a)<(b)?(a):(b))
#endif
#ifndef _PUBLIC_
#define _PUBLIC_ __attribute__((visibility("default")))
#endif
/* C23 function missing from bionic at API 30; the barrier stops the store being optimised away. */
static inline void *memset_explicit(void *p, int c, size_t n) {
	memset(p, c, n);
	__asm__ volatile("" : : "r"(p) : "memory");
	return p;
}
