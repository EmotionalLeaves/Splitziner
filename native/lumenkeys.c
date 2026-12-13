/*
 * lumenkeys: presses keys on a real (kernel-level) virtual keyboard, so apps that ignore Android's
 * injected "Virtual" input device (RetroArch does) still see them. Runs as root:
 *     lumenkeys <linux key code> [more codes...]
 * It creates a keyboard named "Lumen Keys" through /dev/uinput, presses and releases each key, then
 * removes the keyboard. No C library: just the few Linux system calls it needs, for arm64 and x86_64.
 */
typedef unsigned long u64; typedef long s64; typedef unsigned short u16; typedef int s32; typedef unsigned int u32;

#if defined(__aarch64__)
#define SYS_openat 56
#define SYS_ioctl 29
#define SYS_write 64
#define SYS_close 57
#define SYS_nanosleep 101
#define SYS_exit 93
static s64 sc(s64 n, s64 a, s64 b, s64 c, s64 d) {
    register s64 x8 __asm__("x8") = n; register s64 x0 __asm__("x0") = a; register s64 x1 __asm__("x1") = b;
    register s64 x2 __asm__("x2") = c; register s64 x3 __asm__("x3") = d;
    __asm__ volatile("svc 0" : "+r"(x0) : "r"(x8), "r"(x1), "r"(x2), "r"(x3) : "memory");
    return x0;
}
__asm__(".global _start\n_start:\n mov x0, sp\n bl cstart\n");
#elif defined(__x86_64__)
#define SYS_openat 257
#define SYS_ioctl 16
#define SYS_write 1
#define SYS_close 3
#define SYS_nanosleep 35
#define SYS_exit 60
static s64 sc(s64 n, s64 a, s64 b, s64 c, s64 d) {
    s64 r; register s64 r10 __asm__("r10") = d;
    __asm__ volatile("syscall" : "=a"(r) : "a"(n), "D"(a), "S"(b), "d"(c), "r"(r10) : "rcx", "r11", "memory");
    return r;
}
__asm__(".global _start\n_start:\n mov %rsp, %rdi\n and $-16, %rsp\n call cstart\n");
#endif

struct ts { s64 s, ns; };
static void msleep(s64 ms) { struct ts t = { ms / 1000, (ms % 1000) * 1000000 }; sc(SYS_nanosleep, (s64)&t, 0, 0, 0); }
static void quit(int code) { sc(SYS_exit, code, 0, 0, 0); for (;;) {} }

struct input_event { s64 sec, usec; u16 type, code; s32 value; };
struct uinput_user_dev { char name[80]; u16 bustype, vendor, product, version; u32 ff_effects_max; s32 absmax[64], absmin[64], absfuzz[64], absflat[64]; };

#define UI_SET_EVBIT 0x40045564
#define UI_SET_KEYBIT 0x40045565
#define UI_DEV_CREATE 0x5501
#define UI_DEV_DESTROY 0x5502

static int fd;
static void emit(u16 type, u16 code, s32 value) {
    struct input_event e = { 0, 0, type, code, value };
    sc(SYS_write, fd, (s64)&e, sizeof e, 0);
}
static int num(const char *s) { int n = 0; if (!s || !*s) return -1; for (; *s; s++) { if (*s < '0' || *s > '9') return -1; n = n * 10 + (*s - '0'); } return n; }

void cstart(s64 *sp) {
    int argc = (int)sp[0]; char **argv = (char **)(sp + 1);
    if (argc < 2) quit(2);
    fd = (int)sc(SYS_openat, -100, (s64)"/dev/uinput", 1 | 0x800, 0); /* AT_FDCWD, O_WRONLY|O_NONBLOCK */
    if (fd < 0) quit(3);
    sc(SYS_ioctl, fd, UI_SET_EVBIT, 1, 0); /* EV_KEY */
    sc(SYS_ioctl, fd, UI_SET_EVBIT, 0, 0); /* EV_SYN */
    for (int k = 1; k < 128; k++) sc(SYS_ioctl, fd, UI_SET_KEYBIT, k, 0); /* a full keyboard: Android treats it as one */
    struct uinput_user_dev d;
    for (unsigned i = 0; i < sizeof d; i++) ((char *)&d)[i] = 0;
    const char *name = "Lumen Keys"; for (int i = 0; name[i]; i++) d.name[i] = name[i];
    d.bustype = 0x03; d.vendor = 0x1209; d.product = 0x4c4b; d.version = 1;
    if (sc(SYS_write, fd, (s64)&d, sizeof d, 0) != (s64)sizeof d) quit(4);
    if (sc(SYS_ioctl, fd, UI_DEV_CREATE, 0, 0) < 0) quit(5);
    msleep(700); /* let Android notice the new keyboard */
    for (int i = 1; i < argc; i++) {
        int code = num(argv[i]);
        if (code <= 0 || code >= 128) continue;
        emit(1, code, 1); emit(0, 0, 0);
        msleep(160); /* held across several frames, so it's seen */
        emit(1, code, 0); emit(0, 0, 0);
        msleep(120);
    }
    msleep(300);
    sc(SYS_ioctl, fd, UI_DEV_DESTROY, 0, 0);
    sc(SYS_close, fd, 0, 0, 0);
    quit(0);
}
