import tokyoAsset from "@/assets/demo-menu.png.asset.json";
import bodegaAsset from "@/assets/bodega-menu.png.asset.json";
import tapasAsset from "@/assets/tapas-menu.png.asset.json";
import sichuanAsset from "@/assets/sichuan-menu.png.asset.json";
import { MORE_MENUS } from "./menus-more";
import { section, splitEntries } from "./headings";
import { DEMO_DISHES, PAGES as TOKYO_PAGES, composeOrder, type DecodedDish, type Segment } from "./data";

export type Lang = "ja" | "es" | "zh" | "ar" | "ur";
export type Identity = "tokyo" | "bodega" | "tapas" | "sichuan" | "urdu" | "sohag" | "manakish" | "gulf" | "yemeni";

export interface MenuHeading { page: number; local: string; english: string; box: { x: number; y: number; w: number; h: number } }

export interface MenuDef {
  id: string;
  name: string;
  place: string;
  cuisine: string;
  lang: Lang;
  langPair: string;
  image: string;
  w: number;
  h: number;
  /** `printed` = the page number printed on the menu; pages are ordered by it when present. */
  pages: { label: string; y0: number; y1: number; printed?: number }[];
  dishes: DecodedDish[];
  identity: Identity;
  /** What the translated overlay shows on each dish. */
  overlay: "english" | "local";
  note: string;
  /**
   * True while the phone is still fetching the English model for a menu.
   *
   * A scan that outruns its language pack keeps its printed names; the page
   * says so instead of showing the same word twice. The flag clears when the
   * pack lands and the phone sends the translated menu.
   */
  englishPending?: boolean;
  /** Printed section titles: translated in place, never selectable or ordered. */
  headings?: MenuHeading[];
  /** Exact look the decoder sampled for the whole menu; per-dish `visual` wins. */
  visual?: import("./visual").VisualProfile;
}

const d = (id: string, page: number, localName: string, romanized: string, englishName: string, priceText: string, x: number, y: number, w: number, h: number): DecodedDish =>
  ({ id, page, localName, romanized, englishName, priceText, box: { x, y, w, h } });

// La Bodega de Pepe — 379x527, Spanish names over English italics
const bodegaRow = (id: string, page: number, es: string, en: string, price: string, y: number, w: number) => d(id, page, es, es, en, price, 20, y - 7, w, 24);
const BODEGA: DecodedDish[] = [
  bodegaRow("sopa", 0, "Sopa de marisco", "Seafood Soup", "€7.00", 89, 90),
  bodegaRow("gazpacho", 0, "Gazpacho andaluz casero", "Home-made Andalusian Gazpacho", "€7.50", 113, 170),
  bodegaRow("tortilla", 0, "Tortilla de patatas y alcachofas", "Spanish Omelette with Artichokes & Peppers", "€8.00", 135, 270),
  bodegaRow("embutidos", 0, "Plato de embutidos ibéricos", "Platter of Spanish Cured Meats", "€11.00", 157, 150),
  bodegaRow("arroz", 1, "Arroz negro", "Rice with Squid Ink", "€24.00", 218, 90),
  bodegaRow("paellam", 1, "Paella marinera", "Seafood Paella", "€22.50", 241, 100),
  bodegaRow("paellav", 1, "Paella de verduras", "Vegetable Paella", "€20.00", 264, 120),
  bodegaRow("lubina", 1, "Filete de lubina al hinojo", "Sea Bass with Fennel", "€24.00", 287, 130),
  bodegaRow("trucha", 1, "Trucha a la menta", "Trout with Mint", "€22.00", 310, 95),
  bodegaRow("pollo", 1, "Pollo con almendras", "Chicken with Almonds", "€21.00", 333, 110),
  bodegaRow("cerdo", 1, "Cerdo al azafrán", "Pork with Saffron", "€19.00", 356, 95),
  bodegaRow("couscous", 1, "Couscous de verduras a la moruna", "Moorish Vegetable Couscous", "€15.00", 379, 190),
  bodegaRow("fruta", 2, "Fruta del tiempo", "Fresh Fruit", "€5.00", 444, 95),
  bodegaRow("natillas", 2, "Natillas caseras con canela", "Custard with Cinnamon", "€6.00", 466, 145),
  bodegaRow("helado", 2, "Helado casero", "Home-made Ice Cream", "€6.50", 488, 270),
  section(0, "De primero", "Starters", 20, 57, 66, 20),
  section(1, "De segundo", "Mains", 20, 196, 72, 20),
  section(2, "De postre", "Dessert", 20, 422, 64, 20),
];

// 5 Tapas — 1024x1448, printed in English; overlay shows the Spanish to say
const tl = (id: string, es: string, en: string, row: number, w: number, right = false) => d(id, 0, es, es, en, "5 for $15", right ? 516 : 72, 484 + row * 81, w, 34);
const TAPAS: DecodedDish[] = [
  tl("bravas", "Patatas bravas", "Spicy Potatoes", 0, 190),
  tl("tomate", "Ensalada de tomate", "Tomato Salad", 1, 180),
  tl("revuelto", "Revuelto de jamón", "Scrambled Eggs with Ham", 2, 310),
  tl("mejillones", "Mejillones al vapor", "Steamed Mussels", 3, 210),
  tl("pulpo", "Pulpo a la gallega", "Galician-style Octopus", 4, 290),
  tl("boquerones", "Boquerones fritos", "Fried Anchovies", 5, 200),
  tl("vinagre", "Boquerones en vinagre", "Anchovies in Vinegar", 6, 265),
  tl("albondigas", "Albóndigas en salsa", "Meatballs in Sauce", 7, 245),
  tl("jamon", "Jamón ibérico", "Iberian Ham", 8, 155),
  tl("pollo", "Tiras de pollo", "Chicken Fingers", 0, 200, true),
  tl("pinchos", "Pinchos morunos", "Spanish-style Skewered Meat", 1, 350, true),
  tl("croquetas", "Croquetas caseras", "Homemade Croquettes", 2, 280, true),
  tl("calamares", "Calamares a la andaluza", "Andalusian-style Squid Rings", 3, 360, true),
  tl("rusa", "Ensaladilla rusa", "Russian Salad", 4, 180, true),
  tl("tortilla", "Pincho de tortilla", "Spanish Omelette Portion", 5, 320, true),
  tl("pimientos", "Pimientos asados", "Roasted Peppers", 6, 205, true),
  tl("atun", "Ensalada mixta con atún", "Mixed Salad with Tuna", 7, 290, true),
  tl("paella", "Paella mixta", "Mixed Paella", 8, 165, true),
];

// Sichuan grill — 1288x1920, three columns of Chinese
const CH = 49;
const zh = (id: string, local: string, py: string, en: string, price: string, col: 0 | 1 | 2, y: number) =>
  d(id, y < 980 ? 0 : 1, local, py, en, price, [34, 482, 886][col]!, y, local.length * CH + 8, 48);
const SICHUAN: DecodedDish[] = [
  d("wushan", 0, "巫山烤全鱼", "wūshān kǎo quán yú", "Wushan Whole Grilled Fish", "from 50元", 36, 146, 410, 66),
  zh("xianglayu", "香辣鱼", "xiānglà yú", "Spicy Fish", "50元", 0, 268),
  zh("kaoxia", "烤虾", "kǎo xiā", "Grilled Shrimp", "68元", 0, 322),
  zh("niuwa", "烤牛蛙", "kǎo niúwā", "Grilled Bullfrog", "58元", 0, 374),
  zh("kaochi", "烤翅", "kǎo chì", "Grilled Wings", "55元", 0, 428),
  zh("suancai", "酸菜鱼", "suāncài yú", "Pickled Cabbage Fish", "45元", 0, 480),
  zh("shuizhuyu", "水煮鱼", "shuǐzhǔ yú", "Fish in Chili Broth", "50元", 0, 532),
  zh("hongshao", "红烧全鱼", "hóngshāo quán yú", "Braised Whole Fish", "50元", 0, 638),
  zh("laziji", "重庆辣子鸡", "chóngqìng làzǐ jī", "Chongqing Chili Chicken", "35元", 0, 692),
  zh("dapanji", "川味大盘鸡", "chuānwèi dàpán jī", "Big Plate Chicken", "45元", 0, 798),
  zh("penpenxia", "盆盆虾", "pénpén xiā", "Spicy Shrimp Pot", "40元", 0, 852),
  zh("paihuanggua", "拍黄瓜", "pāi huángguā", "Smashed Cucumber", "8元", 1, 310),
  zh("pidan", "皮蛋豆腐", "pídàn dòufu", "Century Egg Tofu", "8元", 1, 418),
  zh("jiangniurou", "酱牛肉", "jiàng niúròu", "Soy-braised Beef", "20元", 1, 728),
  zh("shuizhuniurou", "水煮牛肉", "shuǐzhǔ niúròu", "Beef in Chili Broth", "28元", 2, 446),
  zh("yuxiang", "鱼香肉丝", "yúxiāng ròusī", "Fish-fragrant Pork", "18元", 2, 712),
  zh("liangfen", "川北凉粉", "chuānběi liángfěn", "Chuanbei Jelly Noodles", "8元", 0, 1312),
  zh("koushuiji", "口水鸡", "kǒushuǐ jī", "Mouth-watering Chicken", "20元", 0, 1576),
  zh("fuqi", "夫妻肺片", "fūqī fèipiàn", "Couple's Beef Slices", "20元", 0, 1628),
  zh("ganbian", "干煸牛肉丝", "gānbiān niúròusī", "Dry-fried Beef", "38元", 1, 1080),
  zh("tangcu", "糖醋排骨", "tángcù páigǔ", "Sweet & Sour Ribs", "32元", 1, 1276),
  zh("ziran", "孜然羊肉", "zīrán yángròu", "Cumin Lamb", "38元", 1, 1328),
  zh("guobao", "锅包肉", "guōbāo ròu", "Crispy Sweet Pork", "30元", 1, 1378),
  zh("lazijiding", "辣子鸡丁", "làzǐ jīdīng", "Diced Chili Chicken", "18元", 2, 1368),
  zh("jiachang", "家常豆腐", "jiācháng dòufu", "Home-style Tofu", "18元", 2, 1610),
  zh("huiguo", "回锅肉", "huíguō ròu", "Twice-cooked Pork", "22元", 2, 1710),
  section(0, "特色篇", "Signature Dishes", 100, 25, 290, 85),
  section(1, "热菜篇", "Hot Dishes", 535, 995, 240, 75),
  section(1, "凉菜篇", "Cold Dishes", 105, 1205, 290, 80),
];

/** Order pages by their printed page number (when the menu shows one), remapping dishes to match. */
export function orientPages(m: MenuDef): MenuDef {
  if (!m.pages.some((p) => p.printed != null)) return m;
  const order = m.pages.map((_, i) => i).sort((a, b) => (m.pages[a]!.printed ?? Infinity) - (m.pages[b]!.printed ?? Infinity));
  const remap = <T extends { page: number }>(x: T): T => ({ ...x, page: order.indexOf(x.page) });
  return { ...m, pages: order.map((i) => m.pages[i]!), dishes: m.dishes.map(remap), ...(m.headings ? { headings: m.headings.map(remap) } : {}) };
}

const BASE_MENUS: MenuDef[] = [
  { id: "tokyo", name: "Karaage Diner", place: "Tokyo", cuisine: "Japanese", lang: "ja", langPair: "日本語 → EN", image: tokyoAsset.url, w: 1080, h: 1650, pages: TOKYO_PAGES, dishes: DEMO_DISHES, identity: "tokyo", overlay: "english", note: "Chicken bowls & set meals" },
  { id: "bodega", name: "La Bodega de Pepe", place: "Sevilla", cuisine: "Spanish", lang: "es", langPair: "ES → EN", image: bodegaAsset.url, w: 379, h: 527, pages: [{ label: "De primero", y0: 0, y1: 175 }, { label: "De segundo", y0: 175, y1: 405 }, { label: "De postre", y0: 405, y1: 527 }], dishes: BODEGA, identity: "bodega", overlay: "english", note: "Three-course set menu" },
  { id: "tapas", name: "5 Tapas", place: "Madrid", cuisine: "Tapas bar", lang: "es", langPair: "EN → ES", image: tapasAsset.url, w: 1024, h: 1448, pages: [{ label: "Pick five tapas", y0: 400, y1: 1250 }], dishes: TAPAS, identity: "tapas", overlay: "local", note: "Printed in English — the overlay shows what to say" },
  { id: "sichuan", name: "Wushan Grill", place: "Chengdu", cuisine: "Sichuan", lang: "zh", langPair: "中文 → EN", image: sichuanAsset.url, w: 1288, h: 1920, pages: [{ label: "特色 · Specials", y0: 0, y1: 980 }, { label: "凉菜 · 热菜 · Cold & hot", y0: 980, y1: 1920 }], dishes: SICHUAN, identity: "sichuan", overlay: "english", note: "Grilled fish, cold & hot dishes" },
  ...MORE_MENUS,
];

type Extra = Partial<Pick<DecodedDish, "variants" | "confidence" | "allergens" | "dietaryTags" | "spiceLevel">>;
const v = (id: string, label: string, localLabel: string, localName: string, romanized: string, englishName: string, priceText: string) => ({ id, label, localLabel, localName, romanized, englishName, priceText });

/** Decoder extras per menu/dish: options with their own prices, allergens, spice, confidence. */
const EXTRAS: Record<string, Record<string, Extra>> = {
  tokyo: {
    oyako: { allergens: ["egg", "soy", "gluten"], variants: [
      v("reg", "Regular", "並盛", "親子丼並盛", "oyakodon namimori", "Oyako Bowl · Regular", "¥498"),
      v("big", "Large", "大盛", "親子丼大盛", "oyakodon ōmori", "Oyako Bowl · Large", "¥598"),
      v("xl", "Extra large", "特盛", "親子丼特盛", "oyakodon tokumori", "Oyako Bowl · Extra large", "¥698"),
    ] },
    kimchiset: { spiceLevel: 2 },
  },
  sichuan: {
    wushan: { spiceLevel: 3, allergens: ["fish"], variants: [
      v("caoyu", "Grass carp", "草鱼", "巫山烤草鱼", "wūshān kǎo cǎoyú", "Wushan Grilled Grass Carp", "50元"),
      v("luyu", "Sea bass", "鲈鱼", "巫山烤鲈鱼", "wūshān kǎo lúyú", "Wushan Grilled Sea Bass", "68元"),
      v("jiangtuan", "Catfish", "江团", "巫山烤江团", "wūshān kǎo jiāngtuán", "Wushan Grilled Catfish", "88元"),
    ] },
    xianglayu: { spiceLevel: 3, allergens: ["fish"] }, kaoxia: { allergens: ["shellfish"], spiceLevel: 2 }, penpenxia: { allergens: ["shellfish"], spiceLevel: 3 },
    laziji: { spiceLevel: 3 }, shuizhuyu: { spiceLevel: 3, allergens: ["fish"] }, shuizhuniurou: { spiceLevel: 3 }, koushuiji: { spiceLevel: 2, allergens: ["peanuts", "sesame"] },
    pidan: { allergens: ["egg", "soy"], dietaryTags: ["vegetarian"] }, paihuanggua: { dietaryTags: ["vegan"], allergens: ["sesame"] }, jiachang: { allergens: ["soy"] },
  },
  bodega: {
    sopa: { allergens: ["shellfish", "fish"] }, gazpacho: { dietaryTags: ["vegan"] }, tortilla: { allergens: ["egg"], dietaryTags: ["vegetarian"] },
    paellam: { allergens: ["shellfish"], dietaryTags: ["pescatarian"] }, paellav: { dietaryTags: ["vegan"] }, lubina: { allergens: ["fish"], dietaryTags: ["pescatarian"] },
    pollo: { allergens: ["tree nuts"] }, natillas: { allergens: ["dairy", "egg"] }, helado: { allergens: ["dairy"] },
  },
  sohag: {
    margherita: { variants: [
      v("s", "Small", "صغير", "بيتزا مارجريتا صغير", "bītza margarīta ṣughayyar", "Margherita Pizza · Small", "55 EGP"),
      v("m", "Medium", "وسط", "بيتزا مارجريتا وسط", "bītza margarīta wasaṭ", "Margherita Pizza · Medium", "70 EGP"),
      v("l", "Large", "كبير", "بيتزا مارجريتا كبير", "bītza margarīta kibīr", "Margherita Pizza · Large", "90 EGP"),
    ], allergens: ["dairy", "gluten"], dietaryTags: ["vegetarian"] },
    shrimp: { allergens: ["shellfish", "gluten", "dairy"] },
  },
};

function enrich(m: MenuDef): MenuDef {
  const ex = EXTRAS[m.id];
  // Gulf print is brown ink on saturated yellow; sampling there catches the red rules, so pin the look.
  if (m.id === "gulf") return { ...m, dishes: m.dishes.map((x) => ({ ...x, ...(x.id === "lemonmint" ? { confidence: 0.6 } : {}), visual: { bg: "rgb(247 197 42)", fg: "rgb(74 40 22)", feather: true } })) };
  return ex ? { ...m, dishes: m.dishes.map((x) => ({ ...x, ...ex[x.id] })) } : m;
}

/** Pull recognised section titles out of the decoded dishes. */
export function separateHeadings(m: MenuDef): MenuDef {
  const { dishes, headings } = splitEntries(m.dishes);
  const all = [...(m.headings ?? []), ...headings];
  return { ...m, dishes, ...(all.length ? { headings: all } : {}) };
}

export const MENUS: MenuDef[] = BASE_MENUS.map(separateHeadings).map(orientPages).map(enrich);

/** Register a decoded menu at runtime (an on-device scan), through the same pipeline as the bundled menus. */
export function registerMenu(def: MenuDef): MenuDef {
  const full = orientPages(separateHeadings(def));
  MENUS.push(full);
  return full;
}

/**
 * Replace a menu with an updated copy of itself.
 *
 * A scan can land before its translation pack does; when the pack arrives the
 * phone sends the same menu with English names, and the open page must show
 * them without losing the id, the photo or anything the traveller picked.
 */
export function updateMenu(def: MenuDef): MenuDef | null {
  const i = MENUS.findIndex((m) => m.id === def.id);
  if (i < 0) return null;
  const full = orientPages(separateHeadings({ ...MENUS[i]!, ...def }));
  MENUS[i] = full;
  return full;
}

export const VOICE: Record<Lang, string> = { ja: "ja-JP", es: "es-ES", zh: "zh-CN", ar: "ar-SA", ur: "ur-PK" };

/* ---------------- Native bridge seams ---------------- */

// Languages without handwritten compose templates (scanned menus): a small
// polite frame in the menu's own language, fully offline. Demo languages stay
// on their tuned templates above.
interface PoliteFrame { open: string; openRom: string; items: (name: string, n: number, last: boolean) => string; close: string; closeRom: string }
const POLITE_FRAME: Record<string, PoliteFrame> = {
  ko: { open: "안녕하세요, 주문할게요.", openRom: "Annyeonghaseyo, jumunhalgeyo.", items: (n, q, last) => `${n} ${q}개${last ? "요" : "하고"}`, close: "이걸로 주세요. 감사합니다.", closeRom: "Igeoro juseyo. Gamsahamnida." },
  fr: { open: "Bonjour, nous voudrions commander.", openRom: "Bonjour, nous voudrions commander.", items: (n, q, last) => `${q} ${n}${last ? "." : ","}`, close: "Ce sera tout, merci.", closeRom: "Se sera tout, merci." },
  it: { open: "Scusi, vorremmo ordinare.", openRom: "Scusi, vorremmo ordinare.", items: (n, q, last) => `${q} ${n}${last ? "." : ","}`, close: "È tutto, grazie.", closeRom: "È tutto, grazie." },
  de: { open: "Entschuldigung, wir möchten bestellen.", openRom: "Entschuldigung, wir möchten bestellen.", items: (n, q, last) => `${q}× ${n}${last ? "." : ","}`, close: "Das wäre alles, danke.", closeRom: "Das wäre alles, danke." },
  pt: { open: "Com licença, gostaríamos de pedir.", openRom: "Com licença, gostaríamos de pedir.", items: (n, q, last) => `${q} ${n}${last ? "." : ","}`, close: "É só isso, obrigado.", closeRom: "É só isso, obrigado." },
  ru: { open: "Извините, мы хотим заказать.", openRom: "Izvinite, my khotim zakazat'.", items: (n, q, last) => `${n} — ${q}${last ? "." : ","}`, close: "Это всё, спасибо.", closeRom: "Eto vso, spasibo." },
  tr: { open: "Affedersiniz, sipariş vermek istiyoruz.", openRom: "Affedersiniz, sipariş vermek istiyoruz.", items: (n, q, last) => `${q} ${n}${last ? "." : ","}`, close: "Bu kadar, teşekkürler.", closeRom: "Bu kadar, teşekkürler." },
  vi: { open: "Xin chào, chúng tôi muốn gọi món.", openRom: "Xin chào, chúng tôi muốn gọi món.", items: (n, q, last) => `${q} ${n}${last ? "." : ","}`, close: "Vậy là đủ, cảm ơn.", closeRom: "Vậy là đủ, cảm ơn." },
  id: { open: "Permisi, kami ingin memesan.", openRom: "Permisi, kami ingin memesan.", items: (n, q, last) => `${q} ${n}${last ? "." : ","}`, close: "Cukup, terima kasih.", closeRom: "Cukup, terima kasih." },
  th: { open: "ขอสั่งอาหารด้วยครับ", openRom: "Khô sâng aahan duay khrap.", items: (n, q) => `${n} ${q}`, close: "เท่านี้ครับ ขอบคุณครับ", closeRom: "Thâo nî khrap khộpkhun khrap." },
};

// Native backend seams: the Android shell registers scanned menus and is
// notified when these hooks are ready to receive them.
if (typeof window !== "undefined") {
  const w = window as unknown as {
    __nomadRegisterMenu: (def: MenuDef) => void;
    __nomadUpdateMenu: (def: MenuDef) => void;
    dispatchEvent: (e: Event) => void;
  };
  w.__nomadRegisterMenu = (def: MenuDef) => registerMenu(def);
  w.__nomadUpdateMenu = (def: MenuDef) => updateMenu(def);
  w.dispatchEvent(new CustomEvent("nomad:menus-ready"));
}

const ES_NUM = ["", "Una", "Dos", "Tres", "Cuatro", "Cinco"];
const ZH_NUM = ["", "一份", "两份", "三份", "四份", "五份"];
const AR_NUM = ["", "واحد", "اتنين", "تلاتة", "أربعة", "خمسة"];
const AR_NUM_R = ["", "wāḥid", "itnēn", "talāta", "arbaʿa", "khamsa"];
const UR_NUM = ["", "ایک", "دو", "تین", "چار", "پانچ"];
const UR_NUM_R = ["", "ek", "do", "teen", "chaar", "paanch"];
const ZH_NUM_R = ["", "yí fèn", "liǎng fèn", "sān fèn", "sì fèn", "wǔ fèn"];

/** Polite spoken order in the menu's language, one segment per dish. */
export function composeFor(lang: Lang, items: { dish: DecodedDish; qty: number }[]): Segment[] {
  if (lang === "ja") return composeOrder(items);
  if (lang === "es") {
    const body = items.map(({ dish, qty }, i) => {
      const end = i === items.length - 1 ? "." : ",";
      const t = `${ES_NUM[Math.min(qty, 5)]} de ${dish.localName.toLowerCase()}${end}`;
      return { local: t, romanized: t, english: `${qty} × ${dish.englishName}` };
    });
    return [
      { local: "Perdone, ¿podemos pedir?", romanized: "Perdone, ¿podemos pedir?", english: "Excuse me, may we order?" },
      ...body,
      { local: "Eso es todo, gracias.", romanized: "Eso es todo, gracias.", english: "That's all, thank you." },
    ];
  }
  if (lang === "ar" || lang === "ur") {
    const N = lang === "ar" ? AR_NUM : UR_NUM, NR = lang === "ar" ? AR_NUM_R : UR_NUM_R;
    const body = items.map(({ dish, qty }, i) => {
      const end = i === items.length - 1 ? (lang === "ar" ? "." : "۔") : "،";
      const q = Math.min(qty, 5);
      return { local: `${dish.localName}، ${N[q]}${end}`, romanized: `${dish.romanized}, ${NR[q]}${end === "،" ? "," : "."}`, english: `${qty} × ${dish.englishName}` };
    });
    return lang === "ar"
      ? [{ local: "لو سمحت، عايزين نطلب.", romanized: "Law samaḥt, ʿayzīn noṭlob.", english: "Excuse me, we'd like to order." }, ...body, { local: "بس كده، شكراً.", romanized: "Bass keda, shukran.", english: "That's all, thank you." }]
      : [{ local: "معاف کیجیے، ہم آرڈر دینا چاہتے ہیں۔", romanized: "Maaf kijiye, hum order dena chahte hain.", english: "Excuse me, we'd like to order." }, ...body, { local: "بس اتنا ہی، شکریہ۔", romanized: "Bas itna hi, shukriya.", english: "That's all, thank you." }];
  }
  // Languages with a polite frame but no handwritten template (scanned menus).
  const frame = POLITE_FRAME[lang as string];
  if (frame) {
    const body = items.map(({ dish, qty }, i) => {
      const last = i === items.length - 1;
      const q = Math.min(qty, 5);
      return { local: frame.items(dish.localName, q, last), romanized: `${dish.romanized} ×${q}`, english: `${qty} × ${dish.englishName}` };
    });
    return [
      { local: frame.open, romanized: frame.openRom, english: "Excuse me, we'd like to order." },
      ...body,
      { local: frame.close, romanized: frame.closeRom, english: "That's all, thank you." },
    ];
  }
  const body = items.map(({ dish, qty }, i) => {
    const last = i === items.length - 1;
    const q = Math.min(qty, 5);
    return { local: `${dish.localName}，${ZH_NUM[q]}${last ? "。" : "；"}`, romanized: `${dish.romanized}, ${ZH_NUM_R[q]}${last ? "." : ";"}`, english: `${qty} × ${dish.englishName}` };
  });
  return [
    { local: "你好，我们要点菜。", romanized: "Nǐ hǎo, wǒmen yào diǎn cài.", english: "Hello, we'd like to order." },
    ...body,
    { local: "就这些，谢谢。", romanized: "Jiù zhèxiē, xièxie.", english: "That's all, thank you." },
  ];
}

export function priceRange(m: MenuDef): string {
  const nums = m.dishes.map((x) => parseFloat(x.priceText.replace(/[^0-9.]/g, ""))).filter((n) => n > 0 && !m.dishes[0]!.priceText.startsWith("5 for"));
  if (m.id === "tapas") return "$15 pp";
  if (m.id === "yemeni") return "ask";
  if (!nums.length) return "—";
  const sym = m.dishes[0]!.priceText.includes("€") ? "€" : m.dishes[0]!.priceText.includes("¥") ? "¥" : "";
  const suf = m.lang === "zh" ? "元" : m.lang === "ur" ? " Rs" : m.id === "sohag" ? " EGP" : "";
  return `${sym}${Math.min(...nums)}–${sym}${Math.max(...nums)}${suf}`;
}
