// Mock service layer mirroring the native Kotlin backend contracts.
export enum AiSource { ON_DEVICE = "ON_DEVICE", IN_CLOUD = "IN_CLOUD" }

export interface DecodedDish {
  id: string;
  localName: string;
  englishName: string;
  romanized: string;
  priceText: string;
  page: number;
  // pixel box on the 1080x1650 demo image
  box: { x: number; y: number; w: number; h: number };
  /** What the decoder says this line is: orderable dish or printed section title. */
  kind?: "dish" | "heading";
  /** One printed dish with several options (proteins, sizes), each with its own price. */
  variants?: DishVariant[];
  /** Decoder confidence 0–1; below 0.7 the UI asks the user to double-check. */
  confidence?: number;
  allergens?: string[];
  dietaryTags?: string[];
  spiceLevel?: 0 | 1 | 2 | 3;
  /** Exact look sampled from the photo behind this dish; overrides the menu profile. */
  visual?: import("./visual").VisualProfile;
}

export interface DishVariant {
  id: string;
  /** Short option label, e.g. "Chicken" / "Large". */
  label: string;
  localLabel: string;
  /** Full names used in the cart and the spoken order. */
  localName: string;
  romanized: string;
  englishName: string;
  priceText: string;
}

/** Cart key for a dish or one of its variants. */
export const cartKey = (dishId: string, variantId?: string) => (variantId ? `${dishId}|${variantId}` : dishId);

/** Resolve a cart key to a dish whose names and price are the chosen variant's. */
export function resolveKey(byId: Record<string, DecodedDish>, key: string): DecodedDish | undefined {
  const [id, vid] = key.split("|");
  const dish = id ? byId[id] : undefined;
  if (!dish || !vid) return dish;
  const v = dish.variants?.find((x) => x.id === vid);
  if (!v) return undefined;
  return { ...dish, id: key, localName: v.localName, romanized: v.romanized, englishName: v.englishName, priceText: v.priceText };
}

export const IMG_W = 1080;
export const PAGES = [
  { label: "Bowls & sets", y0: 0, y1: 995 },
  { label: "Fried chicken & sides", y0: 995, y1: 1650 },
];

export const d = (id: string, page: number, localName: string, romanized: string, englishName: string, priceText: string, x: number, y: number, w: number, h: number): DecodedDish =>
  ({ id, page, localName, romanized, englishName, priceText, box: { x, y, w, h } });

export const DEMO_DISHES: DecodedDish[] = [
  d("oyako", 0, "親子丼", "oyakodon", "Oyako Chicken Bowl", "¥498", 178, 30, 295, 210),
  d("salad", 0, "サラダセット", "sarada setto", "Salad Set", "+¥188", 84, 424, 132, 32),
  d("potato", 0, "ポテトサラダセット", "poteto sarada setto", "Potato Salad Set", "+¥218", 266, 424, 152, 32),
  d("pickles", 0, "お新香セット", "oshinko setto", "Pickles Set", "+¥178", 472, 424, 132, 32),
  d("kimchiset", 0, "キムチセット", "kimuchi setto", "Kimchi Set", "+¥178", 668, 424, 132, 32),
  d("karaset", 0, "唐揚げセット", "karaage setto", "Fried Chicken Set", "+¥188", 849, 424, 154, 32),
  d("tonjiru", 0, "豚汁", "tonjiru", "Pork Miso Soup", "+¥120", 736, 620, 106, 46),
  d("asari", 0, "あさり汁", "asari-jiru", "Asari Clam Soup", "+¥100", 926, 620, 106, 46),
  d("karateishoku", 0, "から揚げ定食", "karaage teishoku", "Fried Chicken Meal", "¥608", 778, 930, 210, 28),
  d("negishio", 1, "ねぎ塩から揚げ定食", "negishio karaage teishoku", "Fried Chicken & Salty Green Onion Meal", "¥708", 66, 1156, 252, 52),
  d("yurinchi", 1, "油淋鶏定食", "yūrinchī teishoku", "Chinese-style Fried Chicken Meal", "¥708", 430, 1156, 212, 52),
  d("tartar", 1, "タルタルから揚げ定食", "tarutaru karaage teishoku", "Fried Chicken Meal with Tartar Sauce", "¥708", 774, 1156, 212, 52),
  d("karadon", 1, "から揚げ丼", "karaage-don", "Fried Chicken Bowl", "¥478", 40, 1373, 138, 50),
  d("negidon", 1, "ねぎ塩から揚げ丼", "negishio karaage-don", "Fried Chicken & Salty Green Onion Bowl", "¥578", 190, 1373, 180, 50),
  d("gyudon", 1, "から揚げ牛丼", "karaage gyūdon", "Fried Chicken & Beef Bowl", "¥578", 382, 1373, 136, 50),
  d("yurindon", 1, "油淋鶏丼", "yūrinchī-don", "Chinese-style Fried Chicken Bowl", "¥578", 542, 1373, 158, 50),
  d("tartardon", 1, "タルタルから揚げ丼", "tarutaru karaage-don", "Fried Chicken Bowl with Tartar Sauce", "¥578", 710, 1373, 160, 50),
  d("egg", 1, "生玉子", "nama tamago", "Raw Egg", "¥88", 146, 1578, 68, 22),
  d("cheese", 1, "チーズ", "chīzu", "Cheese", "¥128", 388, 1578, 64, 22),
  d("kimchi", 1, "キムチ", "kimuchi", "Kimchi", "¥128", 786, 1578, 66, 22),
  d("miso", 1, "味噌汁", "misoshiru", "Miso Soup", "¥78", 922, 1550, 62, 36),
  // Section titles the decoder reads; the menu pipeline turns these into non-clickable headings.
  d("h-meal", 0, "から揚げ定食・丼", "karaage teishoku・don", "Fried Chicken Meal & Bowl", "", 60, 775, 460, 50),
  d("h-side", 1, "サイドメニュー", "saido menyū", "Side orders", "", 20, 1548, 82, 50),
];

const COUNTERS = ["", "ひとつ", "ふたつ", "みっつ", "よっつ", "いつつ"];
const COUNTERS_R = ["", "hitotsu", "futatsu", "mittsu", "yottsu", "itsutsu"];

export interface Segment { local: string; romanized: string; english: string; }

/** orderComposer.compose — polite Japanese order, split into spoken segments. */
export function composeOrder(items: { dish: DecodedDish; qty: number }[]): Segment[] {
  const segs: Segment[] = [
    { local: "すみません、注文をお願いします。", romanized: "Sumimasen, chūmon o onegai shimasu.", english: "Excuse me, I'd like to order." },
  ];
  items.forEach(({ dish, qty }, i) => {
    const last = i === items.length - 1;
    const q = Math.min(qty, 5);
    segs.push({
      local: `${dish.localName}を${COUNTERS[q]}${last ? "。" : "、"}`,
      romanized: `${dish.romanized} o ${COUNTERS_R[q]}${last ? "." : ","}`,
      english: `${qty} × ${dish.englishName}`,
    });
  });
  segs.push({ local: "以上でお願いします。", romanized: "Ijō de onegai shimasu.", english: "That's all, thank you." });
  return segs;
}

export const haptic = (p: number | number[] = 12) => {
  if (typeof navigator !== "undefined" && "vibrate" in navigator) navigator.vibrate(p);
};
