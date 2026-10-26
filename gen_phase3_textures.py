"""Generate Phase 3 contact-metamorphic rock textures (preview)."""
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = os.environ.get('GEO_OUT', '_phase3_preview')
os.makedirs(OUT, exist_ok=True)
N = 64


def value_noise(shape, cells, rng):
    h, w = shape
    grid = rng.random((max(2, cells), max(2, cells)))
    img = Image.fromarray((grid * 255).astype(np.uint8), 'L')
    img = img.resize((w, h), Image.BICUBIC)
    return np.asarray(img, dtype=np.float32) / 255.0


def fbm(shape, rng, base_cells=3, octaves=3):
    total = np.zeros(shape, dtype=np.float32)
    amp, norm, cells = 1.0, 0.0, base_cells
    for _ in range(octaves):
        total += amp * value_noise(shape, cells, rng)
        norm += amp
        amp *= 0.5
        cells *= 2
    return total / norm


def shade(base, delta):
    base = np.asarray(base, dtype=np.float32)
    return np.clip(base[None, None, :] + delta[..., None], 0, 255)


def finalize(img, name):
    img = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), 'RGB')
    img = img.resize((16, 16), Image.LANCZOS).convert('RGBA')
    img.save(os.path.join(OUT, name + '.png'))


def hornfels(rng):
    shape = (N, N)
    # 致密细粒、玻璃光泽的角岩：深灰褐 + 细密斑点
    delta = (fbm(shape, rng, 5, 3) - 0.5) * 2 * 10
    img = shade((74, 71, 66), delta)

    speck = np.zeros((N, N), dtype=np.float32)
    for _ in range(150):
        x, y = rng.integers(0, N), rng.integers(0, N)
        speck[y, x] = 1.0
    s = np.asarray(Image.fromarray((speck * 255).astype(np.uint8), 'L')
                   .filter(ImageFilter.GaussianBlur(0.6)), dtype=np.float32) / 255.0
    img = img * (1 - s[..., None] * 0.18) + np.asarray((108, 104, 96))[None, None, :] * (s[..., None] * 0.18)

    # 接触变质保留的微弱层理
    yy = np.mgrid[0:N, 0:N][0].astype(np.float32)
    img += np.sin(yy / 7.0 + rng.random() * 6)[..., None] * 2.5
    return img


def spotted_slate(rng):
    shape = (N, N)
    # 斑点板岩：灰黑色板岩基质 + 深色斑点（红柱石/堇青石斑点）
    delta = (fbm(shape, rng, 4, 3) - 0.5) * 2 * 12
    img = shade((112, 109, 104), delta)

    yy = np.mgrid[0:N, 0:N][0].astype(np.float32)
    img += np.sin(yy / 5.0)[..., None] * 4.0  # 板理

    pil = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), 'RGB')
    draw = ImageDraw.Draw(pil)
    for _ in range(26):
        x, y = int(rng.integers(0, N)), int(rng.integers(0, N))
        r = int(rng.integers(2, 4))
        tone = int(rng.integers(52, 78))
        draw.ellipse([x - r, y - r, x + r, y + r], fill=(tone, tone - 2, tone - 3))
    pil = pil.filter(ImageFilter.GaussianBlur(0.35))
    return np.asarray(pil, dtype=np.float32)


def main():
    finalize(hornfels(np.random.default_rng(20261022)), 'hornfels')
    finalize(spotted_slate(np.random.default_rng(20261023)), 'spotted_slate')

    scale = 8
    sheet = Image.new('RGB', (2 * (16 * scale + 12), 16 * scale + 26), (32, 32, 34))
    draw = ImageDraw.Draw(sheet)
    for i, name in enumerate(['hornfels', 'spotted_slate']):
        img = Image.open(os.path.join(OUT, name + '.png')).convert('RGB')
        img = img.resize((16 * scale, 16 * scale), Image.NEAREST)
        x = i * (16 * scale + 12) + 6
        sheet.paste(img, (x, 4))
        draw.text((x, 16 * scale + 8), name, fill=(220, 220, 220))
    sheet.save(os.path.join(OUT, 'phase3_sheet.png'))
    print('generated', os.listdir(OUT))


if __name__ == '__main__':
    main()
