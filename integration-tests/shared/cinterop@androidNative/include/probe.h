static inline int probe_add(int left, int right) {
    return left + right;
}

static inline int probe_pointer_bits(void) {
    return (int)(sizeof(void *) * 8);
}
