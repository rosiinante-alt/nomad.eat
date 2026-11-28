import type { DecodedDish, Segment } from "./data";
import type { Lang } from "./menus";

/** Sum of the printed prices, formatted like the menu prints them. Null when no item has a plain price. */
export function orderTotal(items: { dish: DecodedDish; qty: number }[]): string | null {
  let sum = 0, pre = "", suf = "", dec = false, any = false;
  for (const { dish, qty } of items) {
    const t = dish.priceText.trim();
    if (/for/i.test(t)) continue;
    const m = /^([^\d]*?)(\d+(?:[.,]\d+)?)(.*)$/.exec(t);
    if (!m || !m[2]) continue;
    const n = parseFloat(m[2].replace(",", "."));
    if (!(n > 0)) continue;
    if (!any) { pre = (m[1] ?? "").replace("+", "").trim(); suf = (m[3] ?? "").trim(); }
    if (m[2].includes(".") || m[2].includes(",")) dec = true;
    sum += n * qty; any = true;
  }
  if (!any) return null;
  const num = dec ? sum.toFixed(2) : String(Math.round(sum));
  return `${pre}${num}${suf ? ` ${suf}` : ""}`;
}

type L = Record<Lang, string>;
const NAMES: Record<string, L> = {
  peanuts: { ja: "ピーナッツ", es: "cacahuetes", zh: "花生", ar: "الفول السوداني", ur: "مونگ پھلی" },
  "tree nuts": { ja: "ナッツ類", es: "frutos secos", zh: "坚果", ar: "المكسرات", ur: "میوے" },
  shellfish: { ja: "甲殻類", es: "marisco", zh: "贝类海鲜", ar: "المأكولات البحرية القشرية", ur: "جھینگا اور سیپ" },
  fish: { ja: "魚", es: "pescado", zh: "鱼", ar: "السمك", ur: "مچھلی" },
  dairy: { ja: "乳製品", es: "lácteos", zh: "奶制品", ar: "الألبان", ur: "دودھ کی چیزیں" },
  egg: { ja: "卵", es: "huevo", zh: "鸡蛋", ar: "البيض", ur: "انڈا" },
  gluten: { ja: "小麦", es: "gluten", zh: "麸质", ar: "الجلوتين", ur: "گلوٹین" },
  soy: { ja: "大豆", es: "soja", zh: "大豆", ar: "الصويا", ur: "سویا" },
  sesame: { ja: "ごま", es: "sésamo", zh: "芝麻", ar: "السمسم", ur: "تل" },
};
const ROM: Record<string, Partial<L>> = {
  peanuts: { ja: "pīnattsu", zh: "huāshēng", ar: "al-fūl as-sūdānī", ur: "moong phali" },
  "tree nuts": { ja: "nattsu-rui", zh: "jiānguǒ", ar: "al-mukassarāt", ur: "mewe" },
  shellfish: { ja: "kōkakurui", zh: "bèilèi hǎixiān", ar: "al-maʾkūlāt al-baḥriyya", ur: "jhinga aur seep" },
  fish: { ja: "sakana", zh: "yú", ar: "as-samak", ur: "machhli" },
  dairy: { ja: "nyūseihin", zh: "nǎi zhìpǐn", ar: "al-albān", ur: "doodh ki cheezein" },
  egg: { ja: "tamago", zh: "jīdàn", ar: "al-bayḍ", ur: "anda" },
  gluten: { ja: "komugi", zh: "fūzhì", ar: "al-glūtīn", ur: "gluten" },
  soy: { ja: "daizu", zh: "dàdòu", ar: "aṣ-ṣōya", ur: "soya" },
  sesame: { ja: "goma", zh: "zhīma", ar: "as-simsim", ur: "til" },
};

/** "I'm allergic to …" in the menu's language, spoken and shown with every order. */
export function allergySegment(lang: Lang, allergens: string[]): Segment | null {
  const keys = allergens.filter((a) => NAMES[a]);
  if (!keys.length) return null;
  const loc = keys.map((k) => NAMES[k]![lang]);
  const rom = keys.map((k) => ROM[k]?.[lang] ?? NAMES[k]![lang]);
  const en = `I'm allergic to ${keys.join(", ")}. Please make sure my food has none.`;
  switch (lang) {
    case "ja": return { local: `${loc.join("、")}のアレルギーがあります。入れないでください。`, romanized: `${rom.join(", ")} no arerugī ga arimasu. Irenaide kudasai.`, english: en };
    case "es": { const t = `Soy alérgico a: ${loc.join(", ")}. Por favor, que mi comida no lo lleve.`; return { local: t, romanized: t, english: en }; }
    case "zh": return { local: `我对${loc.join("、")}过敏，请不要放。`, romanized: `Wǒ duì ${rom.join(", ")} guòmǐn, qǐng búyào fàng.`, english: en };
    case "ar": return { local: `عندي حساسية من ${loc.join("، ")}. من فضلك بدونها.`, romanized: `ʿandi ḥasāsiyya min ${rom.join(", ")}. Min faḍlak bidūnha.`, english: en };
    case "ur": return { local: `مجھے ${loc.join("، ")} سے الرجی ہے۔ براہ کرم کھانے میں نہ ڈالیں۔`, romanized: `Mujhe ${rom.join(", ")} se allergy hai. Barah-e-karam khane mein na daalein.`, english: en };
  }
}
