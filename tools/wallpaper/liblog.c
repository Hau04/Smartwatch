/* stub for Android liblog */
#include <stdarg.h>
int __android_log_print(int prio, const char* tag, const char* fmt, ...) { return 0; }
int __android_log_write(int prio, const char* tag, const char* text) { return 0; }
int __android_log_buf_print(int bufID, int prio, const char* tag, const char* fmt, ...) { return 0; }
void __android_log_evaluate_priority(const char* prio, const char* tag, const char* msg) {}
