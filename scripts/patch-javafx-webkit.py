#!/usr/bin/env python3
"""Removes a private macOS call from JavaFX's web view library, for the Mac App Store.

Usage: patch-javafx-webkit.py path/to/libjfxwebkit.dylib   (arm64, changed in place; sign it after)

App Review rejects JavaFX's libjfxwebkit.dylib for using the non-public function
cache_simulate_memory_warning_event (JDK-8289521, still open as of JavaFX 27). One small function
calls it, MemoryPressureHandler::platformReleaseMemory, and does nothing else: it asks macOS
to drop its caches when the web view itself decides memory is critically low.

This makes that function return without the call, then points the import nothing uses anymore
at a public function whose name is the same length, so nothing in the file moves. It stops
with an error, changing nothing, if the library isn't laid out as expected. If a newer JavaFX
no longer has the call, it says so and leaves the file alone.
"""
import struct
import sys

PRIVATE = b"_cache_simulate_memory_warning_event\0"
PUBLIC = b"_dispatch_source_set_event_handler_f\0"  # <dispatch/source.h>
assert len(PRIVATE) == len(PUBLIC)

# platformReleaseMemory, up to its last instruction: a jump to the private function.
BODY = struct.pack(
    "<8I",
    0x34000121,  # cbz   w1, end
    0x91003008,  # add   x8, x0, #0xc
    0x08DFFD08,  # ldarb w8, [x8]
    0x7100091F,  # cmp   w8, #0x2
    0x54000061,  # b.ne  call
    0x39403C08,  # ldrb  w8, [x0, #0xf]
    0x34000068,  # cbz   w8, end
    0x52800080,  # call: mov w0, #0x4
)
RET = struct.pack("<I", 0xD65F03C0)


def stop(why):
    sys.exit(f"patch-javafx-webkit: {why}; nothing was changed. Has JavaFX been updated?")


def jump_target(word, at):
    """Where a b or bl instruction goes, or None for any other instruction."""
    if word & 0x7C000000 != 0x14000000:
        return None
    offset = word & 0x03FFFFFF
    return at + 4 * (offset - (1 << 26) if offset & (1 << 25) else offset)


def main(path):
    with open(path, "rb") as f:
        data = bytearray(f.read())
    if data[:8] != bytes.fromhex("cffaedfe0c000001"):
        stop("not an arm64 library")
    names = data.count(PRIVATE)
    if names == 0:
        print("patch-javafx-webkit: no private call found, so no patch is needed")
        return
    if names != 2:  # the symbol table, and the list of functions to look up
        stop(f"the function's name appears {names} times, not 2")

    start = data.find(BODY)
    if start < 0 or start % 4 or data.find(BODY, start + 1) >= 0:
        stop("couldn't find platformReleaseMemory")
    jump = start + len(BODY)
    stub = jump_target(struct.unpack_from("<I", data, jump)[0], jump)
    if stub is None or data[jump + 4:jump + 8] != RET:
        stop("platformReleaseMemory doesn't end as expected")

    # __TEXT starts the file, so offsets in it are addresses. Nothing else may use the import.
    words = memoryview(data)[: len(data) // 4 * 4].cast("I")
    callers = [i * 4 for i, w in enumerate(words[: max(stub, jump) // 4 + 1])
               if w & 0x7C000000 == 0x14000000 and jump_target(w, i * 4) == stub]
    words.release()
    if callers != [jump]:
        stop(f"{len(callers)} places call the function, not 1")

    data[jump:jump + 4] = RET
    data = data.replace(PRIVATE, PUBLIC)
    with open(path, "wb") as f:
        f.write(data)
    print("patch-javafx-webkit: removed the call to cache_simulate_memory_warning_event")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
