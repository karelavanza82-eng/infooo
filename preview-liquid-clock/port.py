"""
Line-by-line numpy port of the Kotlin/AGSL liquid glass clock (LiquidGlassClock.kt).
Same steps as the app: glyph mask -> half-resolution distance field (buildLiquidHeight) -> frosted backdrop
(blur) -> AGSL shader (veil, refraction, shade, specular spike, rim). Constants are the SAME as in the Kotlin file.
"""
import numpy as np, cv2
from scipy import ndimage as ndi

# ---- constants shared with LiquidGlassClock.kt -------------------------------------------------
BEVEL_FRAC   = 0.0105   # bevel width = 1.05 % of the clock width
FROST_FRAC   = 0.0065   # backdrop blur sigma = 1.5 % of the clock width
REFRACTION_PX= 3.0
SLOPE_STEP   = 2.0
LIT   = np.array([-0.5000,  0.8660])   # toward the light (screen space, y down): lower-left
DARK  = np.array([ 0.4803, -0.8771])   # side that is shaded: top / right
SHADE = 0.38
SPIKE = 0.85
SPIKE_SIGMA = 1.45
RIM = 0.14
RIM_SIGMA = 0.60
DESAT = 0.0
SPIKE_COLOR = np.array([1.00, 0.95, 0.92])

def build_height(mask, ds=0.5, pad=3):
    """port of buildLiquidHeight: bevel ramp from a euclidean distance field at half resolution, 2x box blur"""
    h, w = mask.shape
    bw = int(round(w*ds)) + 2*pad; bh = int(round(h*ds)) + 2*pad
    m = cv2.resize(mask, (int(round(w*ds)), int(round(h*ds))), interpolation=cv2.INTER_AREA)
    full = np.zeros((bh, bw), np.float32); full[pad:pad+m.shape[0], pad:pad+m.shape[1]] = m
    inside = full >= 0.5
    d2 = ndi.distance_transform_edt(inside)**2
    dmax = np.sqrt(d2.max())
    maxDepth = max((dmax-0.5)/ds, 2.0)
    bevel = float(np.clip(w*BEVEL_FRAC, 2.0, maxDepth*0.9))
    hf = np.zeros_like(full)
    dBox = (np.sqrt(d2)-0.5)/ds
    hf[inside] = 0.5 + 0.5*np.minimum(dBox[inside], bevel)/bevel
    for _ in range(2):
        hf = (np.roll(hf,1,1)+hf+np.roll(hf,-1,1))/3
        hf = (np.roll(hf,1,0)+hf+np.roll(hf,-1,0))/3
    hf = np.round(hf*255)/255
    return hf, bevel, ds, pad

def sample_h(hf, ds, pad, X, Y):
    """bilinear height lookup in box px coordinates (BitmapShader, FILTER_MODE_LINEAR, CLAMP)"""
    u = X*ds + pad - 0.5; v = Y*ds + pad - 0.5
    return ndi.map_coordinates(hf, [v, u], order=1, mode='nearest')

def shade_box(backdrop, mask, veil=0.35, veil_color=(1,1,1), edge_gain=1.0, refraction=REFRACTION_PX):
    """backdrop: float RGB (h,w,3) frosted wallpaper behind the clock box; mask: glyph coverage (h,w)"""
    h, w = mask.shape
    hf, bevel, ds, pad = build_height(mask)
    Y, X = np.mgrid[0:h, 0:w].astype(np.float32); X += 0.5; Y += 0.5
    c = sample_h(hf, ds, pad, X, Y)
    s = SLOPE_STEP
    gx = sample_h(hf,ds,pad,X+s,Y) - sample_h(hf,ds,pad,X-s,Y)
    gy = sample_h(hf,ds,pad,X,Y+s) - sample_h(hf,ds,pad,X,Y-s)
    ln = np.hypot(gx, gy)
    ix = np.where(ln>5e-4, gx/np.maximum(ln,1e-9), 0); iy = np.where(ln>5e-4, gy/np.maximum(ln,1e-9), 0)  # inward
    d = np.maximum(0.0, (c-0.5)*2.0*bevel)
    edge = np.clip(1.0 - d/bevel, 0, 1)*(ln>5e-4)
    # refraction: pull the backdrop from further inside near the rim
    bend = edge*edge*refraction
    px = np.clip(X + ix*bend, 0, w-1).astype(np.float32); py = np.clip(Y + iy*bend, 0, h-1).astype(np.float32)
    col = np.stack([cv2.remap(backdrop[...,k].astype(np.float32), px-0.5, py-0.5, cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE) for k in range(3)], -1)
    # veil + slight desaturation (frosted milk)
    luma = (col*np.array([0.2126,0.7152,0.0722])).sum(-1, keepdims=True)
    col = col*(1-DESAT) + luma*DESAT
    col = col*(1-veil) + np.array(veil_color)*veil
    nx, ny = -ix, -iy                                  # outward normal
    facing = np.maximum(nx*LIT[0] + ny*LIT[1], 0)
    dark   = np.maximum(nx*DARK[0] + ny*DARK[1], 0)
    shade = SHADE*dark*np.power(edge,1.6)
    col = col*(1-shade[...,None])
    spike = SPIKE*facing*np.exp(-(d*d)/(2*SPIKE_SIGMA**2))*(ln>5e-4)
    rim   = RIM*np.exp(-(d*d)/(2*RIM_SIGMA**2))*(ln>5e-4)
    a = np.clip((spike+rim)*edge_gain, 0, 1)[...,None]
    col = col*(1-a) + SPIKE_COLOR*a
    return np.clip(col,0,1)
