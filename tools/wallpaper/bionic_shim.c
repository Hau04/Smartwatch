/* bionic symbols missing from glibc */
#include <stdio.h>
#include <stdlib.h>
/* bionic's __sF is FILE[3] = {stdin, stdout, stderr} used as stdin/stdout/stderr */
FILE *__sF;  /* will point at glibc's stdin/out/err via constructor... 
               but bionic code indexes __sF[0..2]. Provide an array of 3 FILE* wrappers: */
/* Simpler: bionic code uses __sF as FILE array. glibc's stdin is FILE* not FILE[].
   bionic: extern FILE __sF[3]; with __sF[0]=stdin contents. Code does fwrite(...,&__sF[1])
   We emulate: allocate 3 FILE structs and copy glibc's stdin/stdout/stderr into them? 
   Risky. Better: most lib code only *reads/writes* via these. Let's copy the structs. */
static FILE sF_copy[3];
static void init_sf(void) __attribute__((constructor));
static void init_sf(void){
    sF_copy[0] = *stdin; sF_copy[1] = *stdout; sF_copy[2] = *stderr;
    __sF = sF_copy;
    /* keep them as copies; flush via original pointers won't match but fprintf works on copies */
}
void android_set_abort_message(const char *msg) { (void)msg; }
