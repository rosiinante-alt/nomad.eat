import type { DecodedDish } from "./data";
import type { MenuHeading } from "./menus";

/**
 * Section-title recognition. The decoder returns every text block it reads; blocks that
 * are section titles ("De primero", "المشروبات", "热菜篇") become headings: translated in
 * place, but never selectable, priced or ordered.
 */
export type MenuEntry = DecodedDish & { kind?: "dish" | "heading" };

const EN_SECTIONS = /\b(starters?|first course|mains?|second course|desserts?|sweets|drinks|beverages?|juices?|breakfast|lunch|dinner|menu|specials?|special dishes|signature|cold dishes|hot dishes|appetizers?|sides?|side orders|add[- ]ons?|toppings?|set meals|meals? & bowls?|bowls|curries|pastries|calzones|pizza|feteer|chicken|mutton|beef|fish|bbq|soups?|salads?)\b/i;
const LOCAL_SECTIONS = /(primero|segundo|postres?|entrantes|bebidas|篇|菜单|凉菜|热菜|特色|定食|丼|サイド|المشروبات|مشروبات|حلويات|حلو|فطائر|معجنات|الغداء|الغذاء|قائمة|كاري|الصالونات|ناشتہ|ڈرنکس|مشروبات|ڈیزرٹ|ایڈ|چکن|مٹن|بیف|مچھلی|باربی|خاص)/;

const hasPrice = (e: MenuEntry) => /\d/.test(e.priceText) || (e.variants?.length ?? 0) > 0 || e.priceText.trim() === "—";

/** True when a decoded block is a section title rather than something to order. */
export function isHeading(e: MenuEntry): boolean {
  if (e.kind) return e.kind === "heading";
  if (hasPrice(e)) return false;
  return EN_SECTIONS.test(e.englishName) || LOCAL_SECTIONS.test(e.localName);
}

/** Split decoder output into orderable dishes and non-clickable headings. */
export function splitEntries(entries: MenuEntry[]): { dishes: DecodedDish[]; headings: MenuHeading[] } {
  const dishes: DecodedDish[] = [];
  const headings: MenuHeading[] = [];
  for (const e of entries) {
    if (isHeading(e)) headings.push({ page: e.page, local: e.localName, english: e.englishName, box: e.box });
    else dishes.push(e);
  }
  return { dishes, headings };
}

/** A section title as the decoder reports it: text and box, no price. */
export const section = (page: number, local: string, english: string, x: number, y: number, w: number, h: number): MenuEntry =>
  ({ id: `h-${page}-${english}`, page, localName: local, romanized: local, englishName: english, priceText: "", box: { x, y, w, h } });
