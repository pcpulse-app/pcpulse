# Model

`assets/isnet.onnx` is IS-Net general use (Apache-2.0 weights, from the rembg release
`https://github.com/danielgatis/rembg/releases/download/v0.0.0/isnet-general-use.onnx`),
converted to float16 for size:

```python
import onnx
from onnxruntime.transformers.float16 import convert_float_to_float16
m = onnx.load('isnet-general-use.onnx')
onnx.save(convert_float_to_float16(m, keep_io_types=True), 'assets/isnet.onnx')
```

Pre-processing the app uses: RGB, resize to 1024x1024, divide by 255, NCHW, no mean/std.
Post-processing: min-max normalise, smoothstep(0.25, 0.75), guided filter (r=6, eps=1e-4)
with the photo as guide, then bilinear upscale of the alpha to the working photo.
