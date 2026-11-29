# Native frame bridge (initial integration layer)
This commit introduces a JNI transport for tightly packed RGBA8 frames, guarded by size limits and a mutex. The bridge is not yet wired to bsnes or Mupen64Plus core callbacks. It is an integration boundary, not a claim of playable core output.
- Submit frames with NativeVideoBridge.submitFrame(width,height,rgba).
- Native frame copy/query functions support renderer-side retrieval.
- Next: build core submodules for Android and connect their callbacks, respecting each core's pixel format and threading requirements.
