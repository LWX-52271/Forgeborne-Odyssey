"""GPU rendering: moderngl offscreen pipeline (shadow map, textured blocks, sky, ground plane, captions)."""
from __future__ import annotations

import math
import os
import time
from typing import Any

import moderngl
import numpy as np
from PIL import Image, ImageDraw, ImageFont

from .assets import TextureSet
from .mesher import MeshGroup
from .shaders import MAIN_FS, MAIN_VS, SHADOW_FS, SHADOW_VS, SKY_FS, SKY_VS

DEFAULT_HORIZON = (0.855, 0.885, 0.895)
DEFAULT_ZENITH = (0.49, 0.65, 0.83)
DEFAULT_SUBTITLE = "Minecraft 1.20.1 · forgeborneodyssey · offline block-model render"


# --------------------------------------------------------------------------- math
def _normalize(v) -> np.ndarray:
    v = np.asarray(v, dtype=np.float64)
    n = float(np.linalg.norm(v))
    if n < 1e-12:
        raise ValueError("zero-length vector in view definition")
    return v / n


def mat_bytes(m: np.ndarray) -> bytes:
    """Row-major 4x4 (math convention) -> column-major float32 bytes for OpenGL."""
    return np.ascontiguousarray(m.T, dtype="<f4").tobytes()


def look_at(eye, target, up) -> np.ndarray:
    eye = np.asarray(eye, dtype=np.float64)
    target = np.asarray(target, dtype=np.float64)
    up = np.asarray(up, dtype=np.float64)
    f = _normalize(target - eye)
    if abs(float(np.dot(f, _normalize(up)))) > 0.9995:
        raise ValueError("view up vector is parallel to the view direction")
    s = _normalize(np.cross(f, up))
    u = np.cross(s, f)
    m = np.eye(4, dtype=np.float64)
    m[0, :3] = s
    m[1, :3] = u
    m[2, :3] = -f
    m[:3, 3] = -(m[:3, :3] @ eye)
    return m


def perspective(fovy_deg: float, aspect: float, near: float, far: float) -> np.ndarray:
    f = 1.0 / math.tan(math.radians(fovy_deg) * 0.5)
    m = np.zeros((4, 4), dtype=np.float64)
    m[0, 0] = f / aspect
    m[1, 1] = f
    m[2, 2] = (far + near) / (near - far)
    m[2, 3] = 2.0 * far * near / (near - far)
    m[3, 2] = -1.0
    return m


def ortho(left: float, right: float, bottom: float, top: float, near: float, far: float) -> np.ndarray:
    m = np.eye(4, dtype=np.float64)
    m[0, 0] = 2.0 / (right - left)
    m[1, 1] = 2.0 / (top - bottom)
    m[2, 2] = -2.0 / (far - near)
    m[0, 3] = -(right + left) / (right - left)
    m[1, 3] = -(top + bottom) / (top - bottom)
    m[2, 3] = -(far + near) / (far - near)
    return m


# --------------------------------------------------------------------------- procedural ground
def make_ground_texture(size: int = 256, seed: int = 7) -> np.ndarray:
    """Seamlessly tiling dry-grass/earth noise tile (sRGB uint8 RGBA)."""
    rng = np.random.default_rng(seed)
    val = np.zeros((size, size), dtype=np.float64)
    # Multi-octave tile-safe value noise (no plane waves -> little moire when minified at grazing angles).
    for cell, amp in ((64, 0.50), (32, 0.55), (16, 0.70), (8, 0.80), (4, 0.55), (2, 0.42)):
        n = size // cell
        g = rng.normal(0.0, 1.0, (n, n))
        gy = np.arange(size, dtype=np.float64) / cell
        gx = np.arange(size, dtype=np.float64) / cell
        y0 = np.floor(gy).astype(int)
        x0 = np.floor(gx).astype(int)
        fy_ = gy - y0
        fx_ = gx - x0
        fy_ = fy_ * fy_ * (3 - 2 * fy_)
        fx_ = fx_ * fx_ * (3 - 2 * fx_)
        y1 = (y0 + 1) % n
        x1 = (x0 + 1) % n
        y0 %= n
        x0 %= n
        row0 = g[y0][:, x0] * (1 - fx_)[None, :] + g[y0][:, x1] * fx_[None, :]
        row1 = g[y1][:, x0] * (1 - fx_)[None, :] + g[y1][:, x1] * fx_[None, :]
        val += amp * (row0 * (1 - fy_)[:, None] + row1 * fy_[:, None])
    val = (val - val.mean()) / (val.std() + 1e-6)
    base = np.array([0.445, 0.462, 0.318])
    g = base[None, None, :] + val[..., None] * np.array([0.024, 0.028, 0.019])[None, None, :]
    dry = np.clip((val - 0.3) * 0.42, 0.0, 1.0)[..., None] * 0.34
    g = g * (1.0 - dry) + dry * np.array([0.545, 0.505, 0.345])[None, None, :]
    g = g + rng.normal(0.0, 0.010, (size, size, 1))
    arr = np.empty((size, size, 4), dtype=np.uint8)
    arr[..., :3] = np.clip(g, 0.0, 1.0) * 255.0
    arr[..., 3] = 255
    return arr


# --------------------------------------------------------------------------- captions
_FONT_CACHE: dict[tuple[int, bool], Any] = {}


def _load_font(size: int, bold: bool = False):
    key = (size, bold)
    if key in _FONT_CACHE:
        return _FONT_CACHE[key]
    cands = []
    if bold:
        cands += ["C:/Windows/Fonts/msyhbd.ttc", "C:/Windows/Fonts/msyh.ttc"]
    else:
        cands += ["C:/Windows/Fonts/msyh.ttc"]
    cands += ["C:/Windows/Fonts/simhei.ttf", "C:/Windows/Fonts/simsun.ttc", "C:/Windows/Fonts/msyhbd.ttc"]
    font = None
    for p in cands:
        if os.path.isfile(p):
            try:
                font = ImageFont.truetype(p, size)
                break
            except Exception:
                continue
    if font is None:
        try:
            font = ImageFont.load_default(size)
        except Exception:
            font = ImageFont.load_default()
    _FONT_CACHE[key] = font
    return font


def draw_caption(im: Image.Image, caption: str, subtitle: str = "") -> Image.Image:
    if not caption and not subtitle:
        return im
    w, h = im.size
    base = im.convert("RGBA")
    overlay = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(overlay)
    scale = h / 900.0
    margin = max(12, int(round(w * 0.020)))
    f_title = _load_font(max(16, int(round(30 * scale))), bold=True)
    f_sub = _load_font(max(10, int(round(14 * scale))), bold=False)

    def text_w(text: str, font) -> float:
        if not text:
            return 0.0
        box = d.textbbox((0, 0), text, font=font)
        return float(box[2] - box[0])

    title_h = int(round(40 * scale)) if caption else 0
    sub_h = int(round(20 * scale)) if subtitle else 0
    pad_x = int(round(22 * scale))
    pad_y = int(round(13 * scale))
    accent_w = max(3, int(round(5 * scale)))
    gap = int(round(14 * scale)) if title_h and sub_h else 0
    content_w = max(text_w(caption, f_title) if caption else 0.0, text_w(subtitle, f_sub) if subtitle else 0.0)
    bar_w = int(math.ceil(pad_x * 2 + accent_w + 12 * scale + content_w))
    bar_h = pad_y * 2 + title_h + gap + sub_h
    x0 = margin
    y1 = h - margin
    x1 = x0 + bar_w
    y0 = y1 - bar_h
    radius = max(6, int(round(10 * scale)))
    d.rounded_rectangle((x0, y0, x1, y1), radius=radius, fill=(13, 15, 19, 172))
    d.rounded_rectangle((x0 + int(round(11 * scale)), y0 + pad_y, x0 + int(round(11 * scale)) + accent_w, y1 - pad_y),
                        radius=max(1, accent_w // 2), fill=(214, 176, 106, 240))
    tx = x0 + int(round(11 * scale)) + accent_w + int(round(13 * scale))
    ty = y0 + pad_y
    if caption:
        d.text((tx, ty + int(round(2 * scale))), caption, font=f_title, fill=(248, 246, 240, 255))
        ty += title_h + gap
    if subtitle:
        d.text((tx, ty), subtitle, font=f_sub, fill=(206, 212, 218, 235))
    out = Image.alpha_composite(base, overlay).convert("RGB")
    return out


# --------------------------------------------------------------------------- renderer
class Renderer:
    def __init__(self, textures: TextureSet, groups: list[MeshGroup], quality: str = "high",
                 shadow_size: int | None = None, log=print):
        self.textures = textures
        self.quality = quality
        self.log = log
        self.ctx = moderngl.create_standalone_context(require=330)
        ctx = self.ctx
        self.main_prog = ctx.program(vertex_shader=MAIN_VS, fragment_shader=MAIN_FS)
        self.shadow_prog = ctx.program(vertex_shader=SHADOW_VS, fragment_shader=SHADOW_FS)
        self.sky_prog = ctx.program(vertex_shader=SKY_VS, fragment_shader=SKY_FS)
        self.main_prog["u_tex"].value = 0
        self.main_prog["u_shadow"].value = 1
        self.shadow_prog["u_tex"].value = 0
        self.sky_vao = ctx.vertex_array(self.sky_prog, [])
        max_tex = int(ctx.info.get("GL_MAX_TEXTURE_SIZE", 4096))
        if shadow_size is None:
            shadow_size = 4096 if quality == "high" else 2048
        self.shadow_size = max(256, min(int(shadow_size), max_tex))
        self.renderer_info = {
            "gl_vendor": ctx.info.get("GL_VENDOR", ""),
            "gl_renderer": ctx.info.get("GL_RENDERER", ""),
            "gl_version": ctx.info.get("GL_VERSION", ""),
            "shadow_size": self.shadow_size,
            "max_texture_size": max_tex,
        }
        # --- block textures
        self.gl_textures = []
        for t in textures.textures:
            tex = ctx.texture((t.width, t.height), 4, t.arr.tobytes(), alignment=1)
            tex.repeat_x = True
            tex.repeat_y = True
            tex.filter = (moderngl.NEAREST, moderngl.LINEAR_MIPMAP_LINEAR)
            try:
                tex.anisotropy = 4.0
            except Exception:
                pass
            try:
                tex.build_mipmaps()
            except Exception:
                tex.filter = (moderngl.NEAREST, moderngl.NEAREST)
            self.gl_textures.append(tex)
        # --- ground plane texture
        gt = make_ground_texture()
        self.ground_tex = ctx.texture((gt.shape[1], gt.shape[0]), 4, gt.tobytes(), alignment=1)
        self.ground_tex.repeat_x = True
        self.ground_tex.repeat_y = True
        self.ground_tex.filter = (moderngl.LINEAR_MIPMAP_LINEAR, moderngl.LINEAR_MIPMAP_LINEAR)
        self.ground_tex.build_mipmaps()
        # --- mesh groups -> vertex buffers / VAOs
        self.gl_groups: list[dict] = []
        t0 = time.time()
        for g in groups:
            vbo = ctx.buffer(g.data.tobytes())
            nq = int(g.quad_count)
            pat = np.array([0, 1, 2, 0, 2, 3], dtype=np.uint32)
            idx = np.empty((nq, 6), dtype=np.uint32)
            chunk = 250000
            for s in range(0, nq, chunk):
                e = min(nq, s + chunk)
                idx[s:e] = np.arange(s, e, dtype=np.uint32)[:, None] * np.uint32(4) + pat[None, :]
            ibo = ctx.buffer(idx.tobytes())
            del idx
            fmt = "3f 2f 3f 1f"
            attrs = ("in_pos", "in_uv", "in_normal", "in_ao")
            vao = ctx.vertex_array(self.main_prog, [(vbo, fmt, *attrs)], index_buffer=ibo, index_element_size=4)
            svao = None
            if g.pass_id == 0:
                svao = ctx.vertex_array(self.shadow_prog, [(vbo, "3f 24x", "in_pos")], index_buffer=ibo, index_element_size=4)
            self.gl_groups.append({
                "pass_id": g.pass_id, "tex": g.tex, "tint": g.tint, "quad_count": nq, "vertex_count": g.vertex_count,
                "vao": vao, "svao": svao, "vbo": vbo, "ibo": ibo,
            })
            g.data = None  # release CPU copy; GPU buffer holds the geometry now
        self.upload_seconds = time.time() - t0
        # --- shadow map
        self.shadow_tex = ctx.depth_texture((self.shadow_size, self.shadow_size))
        self.shadow_tex.compare_func = ""
        self.shadow_tex.filter = (moderngl.NEAREST, moderngl.NEAREST)
        self.shadow_tex.repeat_x = False
        self.shadow_tex.repeat_y = False
        self.shadow_fbo = ctx.framebuffer(depth_attachment=self.shadow_tex)
        self._light_cache: dict[tuple, np.ndarray] = {}

    # ------------------------------------------------------------------ light
    def light_matrix(self, scene: dict, sun) -> np.ndarray:
        sun = _normalize(sun)
        key = tuple(round(float(c), 5) for c in sun)
        if key in self._light_cache:
            return self._light_cache[key]
        center = np.asarray(scene["center"], dtype=np.float64)
        radius = float(scene["radius"]) + 4.0
        corners = []
        for sx in (-1, 1):
            for sy in (-1, 1):
                for sz in (-1, 1):
                    corners.append(center + radius * np.array([sx, sy, sz], dtype=np.float64))
        corners = np.array(corners)
        dist = 2.0 * radius * 1.8 + 60.0
        eye = center + sun * dist
        up = np.array([0.0, 1.0, 0.0]) if abs(float(sun[1])) < 0.98 else np.array([0.0, 0.0, 1.0])
        view = look_at(eye, center, up)
        lc = corners @ view[:3, :3].T + view[:3, 3]
        cx = 0.5 * (lc[:, 0].min() + lc[:, 0].max())
        cy = 0.5 * (lc[:, 1].min() + lc[:, 1].max())
        half = max(lc[:, 0].max() - lc[:, 0].min(), lc[:, 1].max() - lc[:, 1].min()) * 0.5 * 1.03
        d = -lc[:, 2]
        near = max(0.5, float(d.min()) - 4.0)
        far = float(d.max()) + 4.0
        proj = ortho(cx - half, cx + half, cy - half, cy + half, near, far)
        m = proj @ view
        self._light_cache[key] = m
        return m

    # ------------------------------------------------------------------ view render
    def render_view(self, view: dict, width: int, height: int, scene: dict, log=print) -> tuple[Image.Image, dict]:
        ctx = self.ctx
        name = view["name"]
        ss = float(view.get("ss", 1.5 if self.quality == "high" else 1.0))
        rw = max(width, int(round(width * ss)))
        rh = max(height, int(round(height * ss)))
        eye = np.asarray(view["eye"], dtype=np.float64)
        target = np.asarray(view["target"], dtype=np.float64)
        up = np.asarray(view["up"], dtype=np.float64)
        view_m = look_at(eye, target, up)
        aspect = float(width) / float(height)
        ortho_h = float(view.get("ortho", 0.0) or 0.0)
        dist = float(np.linalg.norm(target - eye))
        diag = float(scene["diag"])
        if ortho_h > 0.0:
            span = dist + diag + 500.0
            proj = ortho(-ortho_h * aspect, ortho_h * aspect, -ortho_h, ortho_h, -span, span)
            cam_kind = "ortho"
        else:
            fov = float(view.get("fov", 50.0))
            near = 0.1
            far = max(1500.0, dist + diag * 1.5 + 200.0)
            proj = perspective(fov, aspect, near, far)
            cam_kind = "perspective"
        viewproj = proj @ view_m
        sun = _normalize(view.get("sun", (0.42, 0.82, 0.38)))
        light_vp = self.light_matrix(scene, sun)
        shadow_on = bool(view.get("shadow", True)) and self.quality != "off"
        horizon = tuple(float(c) for c in view.get("horizon", DEFAULT_HORIZON))
        zenith = tuple(float(c) for c in view.get("zenith", DEFAULT_ZENITH))
        fog_cfg = view.get("fog", "auto")
        if fog_cfg == "auto":
            if ortho_h > 0.0:
                fog = (0.0, 0.0)
            else:
                f0 = max(140.0, 0.8 * dist)
                f1 = dist + diag * 1.6 + 150.0
                fog = (f0, f1)
        elif fog_cfg in (None, False):
            fog = (0.0, 0.0)
        else:
            fog = (float(fog_cfg[0]), float(fog_cfg[1]))
        ground_plane = bool(view.get("surround_plane", cam_kind == "perspective"))
        plane_y = view.get("plane_y")
        if plane_y is None:
            plane_y = scene["auto_plane_y"]

        t_start = time.time()
        color = ctx.texture((rw, rh), 4)
        color.filter = (moderngl.LINEAR, moderngl.LINEAR)
        depth_rb = ctx.depth_renderbuffer((rw, rh))
        fbo = ctx.framebuffer(color_attachments=[color], depth_attachment=depth_rb)
        plane_vbo = plane_ibo = plane_vao = None
        try:
            # ---------------- shadow pass
            ctx.enable(moderngl.DEPTH_TEST)
            ctx.depth_mask = True
            ctx.depth_func = "<"
            ctx.disable(moderngl.BLEND)
            ctx.enable(moderngl.CULL_FACE)
            ctx.cull_face = "back"
            if shadow_on:
                self.shadow_fbo.use()
                ctx.viewport = (0, 0, self.shadow_size, self.shadow_size)
                ctx.clear(depth=1.0)
                self.shadow_prog["u_light_vp"].write(mat_bytes(light_vp))
                for gg in self.gl_groups:
                    if gg["pass_id"] != 0 or gg["svao"] is None:
                        continue
                    self.gl_textures[gg["tex"]].use(location=0)
                    gg["svao"].render(moderngl.TRIANGLES)

            # ---------------- main pass
            fbo.use()
            ctx.viewport = (0, 0, rw, rh)
            ctx.clear(horizon[0], horizon[1], horizon[2], 1.0, depth=1.0)
            # sky gradient (no depth write/test)
            ctx.disable(moderngl.DEPTH_TEST)
            ctx.disable(moderngl.CULL_FACE)
            ctx.depth_mask = False
            self.sky_prog["u_horizon"].value = horizon
            self.sky_prog["u_zenith"].value = zenith
            self.sky_vao.render(moderngl.TRIANGLES, vertices=3)
            ctx.depth_mask = True
            ctx.enable(moderngl.DEPTH_TEST)
            ctx.enable(moderngl.CULL_FACE)
            ctx.cull_face = "back"
            ctx.disable(moderngl.BLEND)

            p = self.main_prog
            p["u_viewproj"].write(mat_bytes(viewproj))
            p["u_light_vp"].write(mat_bytes(light_vp))
            p["u_sun"].value = (float(sun[0]), float(sun[1]), float(sun[2]))
            p["u_cam"].value = (float(eye[0]), float(eye[1]), float(eye[2]))
            p["u_fog"].value = (float(fog[0]), float(fog[1]))
            p["u_fog_color"].value = horizon
            p["u_shadow_texel"].value = (1.0 / self.shadow_size, 1.0 / self.shadow_size)
            p["u_shadow_bias"].value = float(view.get("shadow_bias", 0.0009))
            p["u_shadow_normal_offset"].value = float(view.get("shadow_normal_offset", 0.10))
            p["u_shadow_strength"].value = float(view.get("shadow_strength", 0.82))
            p["u_shadow_enabled"].value = 1 if shadow_on else 0
            p["u_exposure"].value = float(view.get("exposure", 1.0))
            p["u_ambient"].value = float(view.get("ambient", 0.55))
            p["u_sun_intensity"].value = float(view.get("sun_intensity", 1.0))
            self.shadow_tex.use(location=1)

            # ground plane (own mesh through the same shader)
            if ground_plane:
                c = scene["center"]
                ext = max(1800.0, diag * 4.0)
                tile = 18.0
                x0, x1 = c[0] - ext, c[0] + ext
                z0, z1 = c[2] - ext, c[2] + ext
                verts = np.array([
                    [x0, plane_y, z0, x0 / tile, z0 / tile, 0, 1, 0, 1],
                    [x0, plane_y, z1, x0 / tile, z1 / tile, 0, 1, 0, 1],
                    [x1, plane_y, z1, x1 / tile, z1 / tile, 0, 1, 0, 1],
                    [x1, plane_y, z0, x1 / tile, z0 / tile, 0, 1, 0, 1],
                ], dtype=np.float32)
                pidx = np.array([0, 1, 2, 0, 2, 3], dtype=np.uint32)
                plane_vbo = ctx.buffer(verts.tobytes())
                plane_ibo = ctx.buffer(pidx.tobytes())
                plane_vao = ctx.vertex_array(p, [(plane_vbo, "3f 2f 3f 1f", "in_pos", "in_uv", "in_normal", "in_ao")],
                                             index_buffer=plane_ibo, index_element_size=4)
                self.ground_tex.use(location=0)
                p["u_tint"].value = (1.0, 1.0, 1.0)
                p["u_alpha_cut"].value = 0.5
                p["u_blend"].value = 0
                plane_vao.render(moderngl.TRIANGLES)

            # opaque + cutout pass
            p["u_alpha_cut"].value = 0.5
            p["u_blend"].value = 0
            drawn_quads = 0
            for gg in self.gl_groups:
                if gg["pass_id"] != 0:
                    continue
                self.gl_textures[gg["tex"]].use(location=0)
                p["u_tint"].value = gg["tint"]
                gg["vao"].render(moderngl.TRIANGLES)
                drawn_quads += gg["quad_count"]

            # translucent pass (back-to-front not sorted; rare in this build)
            trans_groups = [gg for gg in self.gl_groups if gg["pass_id"] == 1]
            if trans_groups:
                ctx.enable(moderngl.BLEND)
                ctx.blend_func = (moderngl.SRC_ALPHA, moderngl.ONE_MINUS_SRC_ALPHA)
                ctx.depth_mask = False
                p["u_alpha_cut"].value = 0.02
                p["u_blend"].value = 1
                for gg in trans_groups:
                    self.gl_textures[gg["tex"]].use(location=0)
                    p["u_tint"].value = gg["tint"]
                    gg["vao"].render(moderngl.TRIANGLES)
                ctx.depth_mask = True
                ctx.disable(moderngl.BLEND)

            raw = fbo.read(components=3, alignment=1)
            gpu_seconds = time.time() - t_start
            im = Image.frombytes("RGB", (rw, rh), raw).transpose(Image.Transpose.FLIP_TOP_BOTTOM)
            if (rw, rh) != (width, height):
                im = im.resize((width, height), Image.Resampling.LANCZOS)
        finally:
            for obj in (plane_vao, plane_vbo, plane_ibo, fbo, depth_rb, color):
                if obj is not None:
                    try:
                        obj.release()
                    except Exception:
                        pass
        caption = str(view.get("caption") or "")
        subtitle = view.get("subtitle")
        if subtitle is None:
            subtitle = DEFAULT_SUBTITLE
        subtitle = str(subtitle)
        if caption or subtitle:
            im = draw_caption(im, caption, subtitle)
        info = {
            "camera_kind": cam_kind,
            "render_size": [rw, rh],
            "gpu_seconds": round(gpu_seconds, 3),
            "shadow": shadow_on,
            "shadow_map_size": self.shadow_size,
            "fog": [float(fog[0]), float(fog[1])],
            "surround_plane": ground_plane,
            "plane_y": float(plane_y) if ground_plane else None,
            "opaque_quads": drawn_quads,
            "translucent_groups": len(trans_groups),
            "light_vp": [[float(v) for v in row] for row in light_vp],
        }
        return im, info
