/**
 * Visual identity contract the decoder returns so overlays blend into the photo.
 * Any field left out falls back to the menu's `.ident-<identity>` tokens in styles.css.
 */
export interface VisualProfile {
  /** Paper colour behind the printed text (sampled from the photo). */
  bg?: string;
  /** Ink colour of the printed text. */
  fg?: string;
  selectedBg?: string;
  selectedFg?: string;
  fontFamily?: string;
  fontWeight?: number;
  fontStyle?: "normal" | "italic";
  textTransform?: "none" | "uppercase" | "capitalize";
  borderRadius?: string;
  /** Soft edge so the mask feathers into the paper instead of a hard box. */
  feather?: boolean;
}

type Box = { x: number; y: number; w: number; h: number };

/** CSS variables read by the `overlay-pill` utility. */
export function profileVars(p?: VisualProfile): Record<string, string> {
  if (!p) return {};
  const v: Record<string, string> = {};
  if (p.bg) v["--ov-bg"] = p.bg;
  if (p.fg) v["--ov-fg"] = p.fg;
  if (p.selectedBg) v["--ov-sel-bg"] = p.selectedBg;
  if (p.selectedFg) v["--ov-sel-fg"] = p.selectedFg;
  if (p.fontFamily) v["--ov-font"] = p.fontFamily;
  if (p.fontWeight) v["--ov-weight"] = String(p.fontWeight);
  if (p.fontStyle) v["--ov-style"] = p.fontStyle;
  if (p.textTransform) v["--ov-case"] = p.textTransform;
  if (p.borderRadius) v["--ov-radius"] = p.borderRadius;
  if (p.feather) v["--ov-feather"] = "1";
  return v;
}

const lum = (r: number, g: number, b: number) => 0.2126 * r + 0.7152 * g + 0.0722 * b;

/**
 * Client fallback when the decoder sends a box but no colours: read the pixels just
 * outside the box edges (the paper), take the median as background, and the pixel
 * furthest from it inside the box as ink. Returns null when the image is cross-origin tainted.
 */
export function sampleProfile(img: HTMLImageElement, box: Box): VisualProfile | null {
  try {
    const c = document.createElement("canvas");
    const pad = 3;
    const x0 = Math.max(0, Math.floor(box.x - pad)), y0 = Math.max(0, Math.floor(box.y - pad));
    const w = Math.min(img.naturalWidth - x0, Math.ceil(box.w + pad * 2)), h = Math.min(img.naturalHeight - y0, Math.ceil(box.h + pad * 2));
    if (w <= 0 || h <= 0) return null;
    c.width = w; c.height = h;
    const ctx = c.getContext("2d", { willReadFrequently: true });
    if (!ctx) return null;
    ctx.drawImage(img, x0, y0, w, h, 0, 0, w, h);
    const px = ctx.getImageData(0, 0, w, h).data;
    const edge: [number, number, number][] = [];
    const all: [number, number, number][] = [];
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
      const i = (y * w + x) * 4;
      const rgb: [number, number, number] = [px[i] ?? 0, px[i + 1] ?? 0, px[i + 2] ?? 0];
      all.push(rgb);
      if (x < 2 || y < 2 || x >= w - 2 || y >= h - 2) edge.push(rgb);
    }
    edge.sort((a, b) => lum(...a) - lum(...b));
    const bg = edge[Math.floor(edge.length / 2)];
    if (!bg) return null;
    let ink = bg, far = 0;
    for (const p of all) { const dd = Math.abs(lum(...p) - lum(...bg)); if (dd > far) { far = dd; ink = p; } }
    const hex = (p: [number, number, number]) => `rgb(${p[0]} ${p[1]} ${p[2]})`;
    return { bg: hex(bg), fg: far > 60 ? hex(ink) : lum(...bg) > 128 ? "rgb(30 30 30)" : "rgb(245 245 245)", feather: true };
  } catch {
    return null;
  }
}
