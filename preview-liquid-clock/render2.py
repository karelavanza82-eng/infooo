import numpy as np, cv2, sys
from PIL import Image
from glyph import clock_mask
import port
VEIL = 0.40; VC = np.array([1.0, 0.96, 0.94], np.float32)
ref8 = np.asarray(Image.open("/mnt/user-data/uploads/1001340345_1.jpg").convert("RGB"))
ref = ref8.astype(np.float32)/255
H,W = ref.shape[:2]
box=(68,258,1013,1270); l,t,r,b = box; bw,bh=r-l,b-t
m_full = clock_mask(box, W, H, 0.0)
# ---- reconstruct the wallpaper behind the digits ------------------------------------------------
# core of each digit (away from the bevel) = frosted backdrop + veil  ->  undo the veil
core = cv2.erode((m_full>0.9).astype(np.uint8), np.ones((25,25),np.uint8))>0
est = np.clip((ref - VEIL*VC)/(1-VEIL), 0, 1)
known = ref.copy(); known[core] = est[core]
unknown = (cv2.dilate((m_full>0.05).astype(np.uint8), np.ones((37,37),np.uint8)) > 0) & (~core)
sm = 3
k8 = (known*255).astype(np.uint8)
small = cv2.resize(k8,(W//sm,H//sm),interpolation=cv2.INTER_AREA)
um = cv2.resize(unknown.astype(np.uint8)*255,(W//sm,H//sm),interpolation=cv2.INTER_NEAREST)
inp = cv2.resize(cv2.inpaint(small, um, 6, cv2.INPAINT_TELEA),(W,H),interpolation=cv2.INTER_CUBIC).astype(np.float32)/255
fillmask = cv2.GaussianBlur((unknown|core).astype(np.float32),(0,0),2)[...,None]
wall = known*(1-fillmask) + np.where(core[...,None], est, inp)*fillmask
Image.fromarray((np.clip(wall,0,1)*255).astype(np.uint8)).save("wall_clean.png")
frost = cv2.GaussianBlur(wall,(0,0),bw*port.FROST_FRAC)
cb = frost[t:b, l:r]; cm = m_full[t:b, l:r]
out = port.shade_box(cb, cm, veil=VEIL, veil_color=tuple(VC))
res = wall.copy(); a = cm[...,None]
res[t:b,l:r] = res[t:b,l:r]*(1-a) + out*a
res8 = (np.clip(res,0,1)*255).astype(np.uint8)
Image.fromarray(res8).save("preview_full.png")
np.save("mask.npy", m_full)
y0,y1 = 200,1330
side = np.concatenate([ref8[y0:y1], res8[y0:y1]], axis=1)
Image.fromarray(side).resize((side.shape[1]//2, side.shape[0]//2), Image.LANCZOS).save("side.png")
