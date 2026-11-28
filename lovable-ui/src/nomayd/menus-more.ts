import sohagAsset from "@/assets/sohag-pizza-menu.png.asset.json";
import manakishAsset from "@/assets/manakish-menu.png.asset.json";
import gulfAsset from "@/assets/gulf-family-menu.png.asset.json";
import yemeniAsset from "@/assets/yemeni-breakfast-menu.png.asset.json";
import urduAsset from "@/assets/urdu-spiral-menu.jpg.asset.json";
import type { DecodedDish } from "./data";
import type { MenuDef } from "./menus";
import { section } from "./headings";

const d = (id: string, page: number, localName: string, romanized: string, englishName: string, priceText: string, x: number, y: number, w: number, h: number): DecodedDish =>
  ({ id, page, localName, romanized, englishName, priceText, box: { x, y, w, h } });

// Abnaa Sohag — 375x533, two Arabic columns on brown panels
const sp = (id: string, ar: string, ro: string, en: string, p: number, row: number) => d(id, 0, ar, ro, en, `${p} EGP`, 240, 186 + row * 31.3, 116, 22);
const sf = (id: string, ar: string, ro: string, en: string, p: number, row: number) => d(id, 0, ar, ro, en, `${p} EGP`, 92, 186 + row * 31.3, 84, 22);
const SOHAG: DecodedDish[] = [
  sp("margherita", "بيتزا مارجريتا", "bītza margarīta", "Margherita Pizza", 55, 0),
  sp("cheese", "بيتزا تشيز لافر", "bītza tshīz lāvar", "Cheese Lover Pizza", 60, 1),
  sp("supreme", "بيتزا سوبر سوبريم", "bītza sūbar sūbrīm", "Super Supreme Pizza", 50, 2),
  sp("pepperoni", "بيتزا بيبروني", "bītza bibirūni", "Pepperoni Pizza", 65, 3),
  sp("shrimp", "بيتزا جمبري", "bītza gambari", "Shrimp Pizza", 70, 4),
  sp("bbq", "بيتزا فراخ باربيكيو", "bītza firākh barbikyu", "BBQ Chicken Pizza", 75, 5),
  sp("veg", "بيتزا خضراوات", "bītza khadrawāt", "Vegetable Pizza", 45, 6),
  sp("mixcheese", "بيتزا مكس جبن", "bītza miks gibna", "Mixed Cheese Pizza", 40, 7),
  sf("meshaltet", "فطير مشلتت", "fiṭīr mishaltit", "Layered Feteer", 20, 0),
  sf("sugar", "فطير بالسكر", "fiṭīr bis-sukkar", "Sugar Feteer", 10, 1),
  sf("jam", "فطير بالمربى", "fiṭīr bil-mrabba", "Jam Feteer", 10, 2),
  sf("nutella", "فطير بالنوتيلا", "fiṭīr bin-nutella", "Nutella Feteer", 25, 3),
  sf("sausage", "فطير سجق", "fiṭīr sugu'", "Sausage Feteer", 30, 4),
  sf("hotdog", "فطير هوت دوج", "fiṭīr hot dog", "Hot Dog Feteer", 27, 5),
  sf("pastrami", "فطير بسطرمة", "fiṭīr basṭirma", "Pastrami Feteer", 22, 6),
  sf("mixfeteer", "فطير مكس جبن", "fiṭīr miks gibna", "Mixed Cheese Feteer", 30, 7),
  section(0, "فطائر", "Feteer", 60, 140, 82, 30),
  section(0, "بيتزا إيطالي", "Italian Pizza", 215, 142, 122, 32),
];

// Manakish Bakery — 640x960, navy board, two columns
const ml = (id: string, ar: string, ro: string, en: string, p: number, y: number) => d(id, 0, ar, ro, en, `${p}`, 176, y - 11, 128, 22);
const mr = (id: string, ar: string, ro: string, en: string, p: number, y: number) => d(id, 0, ar, ro, en, `${p}`, 392, y - 11, 128, 22);
const MANAKISH: DecodedDish[] = [
  ml("bechamel-l", "مكرونة بشاميل كبير", "makarōna bashamel kbīr", "Large Béchamel Pasta", 300, 397),
  ml("bechamel-s", "مكرونة بشاميل صغير", "makarōna bashamel ṣghīr", "Small Béchamel Pasta", 200, 426),
  ml("mahshi", "محشي 4 قطع", "maḥshi arbaʿ qiṭaʿ", "Stuffed Vegetables (4 pcs)", 300, 454),
  ml("fries", "طلب شبس", "ṭalab shibs", "Fries", 200, 479),
  ml("chococake", "كيكة شوكولاتة", "kēkat shokolāta", "Chocolate Cake", 200, 567),
  ml("cupcakes", "كب كيك 10 قطع", "kab kēk ʿashr qiṭaʿ", "Cupcakes (10 pcs)", 250, 597),
  ml("honeycomb", "خلية نحل", "khaliyyet naḥl", "Honeycomb Buns", 200, 627),
  ml("zalabia", "زلابية نوتيلا", "zalābiya nutella", "Nutella Zalabia", 250, 659),
  ml("sweetcalzone", "فطيرة كالزوني حلوة", "faṭīret kalzōni ḥilwe", "Sweet Calzone", 250, 686),
  mr("cz-hotdog", "فطيرة كالزوني هوت دوك", "faṭīret kalzōni hot dog", "Hot Dog Calzone", 250, 508),
  mr("cz-chicken", "فطيرة كالزوني فراخ", "faṭīret kalzōni frākh", "Chicken Calzone", 250, 538),
  mr("cz-beef", "فطيرة كالزوني لحمة", "faṭīret kalzōni laḥme", "Beef Calzone", 250, 567),
  mr("cz-cheese", "فطيرة كالزوني جبنة و خضار", "faṭīret kalzōni jibne w khuḍār", "Cheese & Veg Calzone", 250, 600),
  mr("cz-manakish", "فطيرة كالزوني منافيش", "faṭīret kalzōni manāqīsh", "Manakish Calzone", 300, 630),
  mr("fatayer", "فطاير 10 قطع", "faṭāyer ʿashr qiṭaʿ", "Fatayer (10 pcs)", 250, 660),
  mr("sambousek", "سمبوسة لحمة و جبنة 10 قطع", "sambūsa laḥme w jibne", "Meat & Cheese Sambousek (10)", 250, 683),
  mr("minipizza", "ميني بيتزا 10 قطع", "mini pītza ʿashr qiṭaʿ", "Mini Pizza (10 pcs)", 250, 708),
  section(0, "الغذاء", "Lunch", 148, 340, 82, 28),
  section(0, "حلو", "Sweets", 148, 513, 64, 26),
  section(0, "المعجنات", "Pastries", 365, 450, 92, 28),
];

// Gulf family kitchen — 347x450, small dense print
const gc = (id: string, ar: string, ro: string, en: string, p: number, y: number) => d(id, 0, ar, ro, en, `${p}`, 262, y, 66, 10);
const gd = (id: string, ar: string, ro: string, en: string, p: number, x: number, y: number, w: number) => d(id, 0, ar, ro, en, `${p}`, x, y, w, 10);
const GULF: DecodedDish[] = [
  gd("orange", "برتقال طازج", "burtuqāl ṭāzaj", "Fresh Orange Juice", 14, 112, 14, 48),
  gd("cocktail", "عصير كوكتيل طازج", "ʿaṣīr koktēl ṭāzaj", "Fresh Cocktail Juice", 14, 108, 25, 52),
  gd("mango", "مانجو بالروب / شيك", "mango bir-rūb / shēk", "Mango with Yogurt / Shake", 12, 110, 36, 50),
  gd("laban", "روب حلو أو مالح", "rūb ḥelu aw māleḥ", "Sweet or Salty Laban", 8, 110, 47, 50),
  gd("lemonmint", "ليمون بالنعناع الطبيعي", "lēmūn bin-naʿnāʿ", "Fresh Lemon & Mint", 10, 40, 14, 46),
  gd("pineapple", "عصير الأناناس", "ʿaṣīr al-ananās", "Pineapple Juice", 15, 50, 25, 36),
  gd("soda", "مشروبات غازية", "mashrūbāt ghāziya", "Soft Drinks", 3, 44, 36, 42),
  gd("water", "ماء", "māʾ", "Water", 2, 66, 47, 20),
  gc("curry-shrimp", "كاري الربيان", "kāri ar-rubyān", "Shrimp Curry", 39, 70),
  gc("curry-chicken", "كاري الدجاج", "kāri ad-dajāj", "Chicken Curry", 24, 80),
  gc("curry-meat", "كاري اللحم", "kāri al-laḥam", "Meat Curry", 34, 91),
  gc("curry-chicken-r", "كاري الدجاج بالروبة", "kāri ad-dajāj bir-rūba", "Chicken Curry with Yogurt", 29, 102),
  gc("curry-shrimp-r", "كاري الربيان بالروبة", "kāri ar-rubyān bir-rūba", "Shrimp Curry with Yogurt", 44, 113),
  gc("curry-veg", "كاري الخضار المشكلة", "kāri al-khuḍār al-mushakkala", "Mixed Vegetable Curry", 21, 125),
];

// Yemeni breakfast — 1000x1196, printed in English; overlay shows the Arabic to say
const y = (id: string, page: number, ar: string, ro: string, en: string, x: number, yy: number, w: number) => d(id, page, ar, ro, en, "—", x, yy, w, 30);
const YEMENI: DecodedDish[] = [
  y("fasoliaegg", 0, "فاصوليا مع البيض", "fāṣūlya maʿ al-bayḍ", "Fasolia with Egg", 543, 72, 245),
  y("kibdah", 0, "كبدة", "kibdah", "Liver (Kibdah)", 274, 160, 196),
  y("shakshouka", 0, "بيض شكشوكة", "bayḍ shakshūka", "Shakshookah Egg", 776, 218, 208),
  y("friedlamb", 0, "لحم صغار", "laḥm ṣighār", "Fried Lamb", 64, 323, 172),
  y("friedegg", 0, "بيض عيون", "bayḍ ʿuyūn", "Fried Egg", 576, 397, 130),
  y("mixedliver", 0, "كبدة مشكل", "kibdah mushakkal", "Mixed Liver with Fried", 106, 473, 306),
  y("fasolia", 0, "فاصوليا", "fāṣūlya", "Fasolia", 303, 560, 102),
  y("tuna", 0, "قلابة تونه", "qilābat tūna", "Tuna Qilabat", 776, 560, 166),
  y("mulawwah", 1, "ملوح", "mulawwaḥ", "Mulawwah", 760, 745, 148),
  y("foul", 1, "فول", "fūl", "Foul", 310, 770, 64),
  y("bread", 1, "خبز عربي", "khubz ʿarabi", "Arabian Bread", 323, 910, 154),
  y("rashosh", 1, "رشوش", "rashūsh", "Rashosh", 323, 1071, 104),
  section(0, "قائمة الأفطار", "Breakfast Menu", 70, 65, 390, 40),
];

// Urdu spiral menu — the two-page spread cut into two separate pages stacked (815x1180 each).
// Original photo coords: left page origin (110,110); right page origin (978,110) scaled 815/837.
const L = (id: string, ur: string, ro: string, en: string, p: number, x1: number, x2: number, yc: number) => d(id, 0, ur, ro, en, `${p} Rs`, x1 - 110, yc - 110 - 18, x2 - x1, 36);
const k = 815 / 837;
const R = (id: string, ur: string, ro: string, en: string, p: number, x1: number, x2: number, yc: number) => d(id, 1, ur, ro, en, `${p} Rs`, Math.round((x1 - 978) * k), yc - 110 + 1180 - 18, Math.round((x2 - x1) * k), 36);
const URDU: DecodedDish[] = [
  L("bater", "بٹیر کڑاہی دیسی گھی میں", "baṭer kaṛāhi desi ghee mein", "Quail Karahi in Desi Ghee", 2000, 318, 466, 280),
  L("bater-h", "بٹیر کڑاہی دیسی گھی میں ہاف", "baṭer kaṛāhi hāf", "Quail Karahi (Half)", 1050, 290, 466, 332),
  L("desichicken", "دیسی چکن کڑاہی دیسی گھی میں", "desi chicken kaṛāhi", "Desi Chicken Karahi", 2400, 286, 466, 380),
  L("desichicken-h", "دیسی چکن کڑاہی ہاف", "desi chicken kaṛāhi hāf", "Desi Chicken Karahi (Half)", 1250, 258, 466, 428),
  L("desiplate", "دیسی چکن فی پلیٹ", "desi chicken fi plate", "Desi Chicken per Plate", 600, 350, 466, 470),
  L("kahwa", "قہوہ", "qahwa", "Kahwa Green Tea", 30, 420, 456, 632),
  L("doodhpatti", "سپیشل دودھ پتی", "special doodh patti", "Special Milk Tea", 50, 352, 456, 680),
  L("water", "منرل واٹر بڑی", "mineral water baṛi", "Large Mineral Water", 70, 356, 456, 730),
  L("lassi", "لسی فی گلاس", "lassi fi glass", "Lassi (per glass)", 90, 790, 870, 265),
  L("malai", "ملائی فی پلیٹ", "malāi fi plate", "Fresh Cream (Malai)", 200, 788, 870, 316),
  L("omelette", "انڈہ آملیٹ فی پلیٹ", "anḍa omelette", "Omelette", 100, 748, 870, 365),
  L("friedegg", "انڈہ فرائی", "anḍa fry", "Fried Egg", 50, 808, 870, 408),
  L("chanay", "شاہی چنے فی پلیٹ", "shāhi chanay", "Royal Chickpeas", 100, 755, 870, 458),
  L("daal", "دیسی گھی کی شاہی دال", "desi ghee ki shāhi daal", "Royal Daal in Ghee", 200, 738, 870, 506),
  L("paye", "چھوٹے پائے", "chhoṭe pāye", "Trotters (single)", 300, 724, 870, 552),
  L("dahi", "دہی فی پلیٹ", "dahi fi plate", "Yogurt", 60, 792, 870, 603),
  L("roti", "روٹی فی کس", "roṭi fi kas", "Roti (each)", 40, 778, 852, 735),
  L("raita", "رائتہ", "rāyta", "Raita", 50, 816, 852, 783),
  L("salad", "سلاد", "salād", "Salad", 50, 816, 852, 830),
  L("icecream", "آئس کریم کپ", "ice cream cup", "Ice Cream Cup", 100, 758, 852, 1018),
  L("kheer", "کھیر فی کس", "kheer fi kas", "Rice Pudding (Kheer)", 140, 778, 852, 1066),
  L("halwa", "گاجر کا حلوہ فی پلیٹ", "gājar ka ḥalwa", "Carrot Halwa", 140, 732, 852, 1115),
  R("kebabkarahi", "چکن کڑاہی کباب (درجن)", "chicken kaṛāhi kabāb", "Chicken Karahi Kebab (dozen)", 1600, 1165, 1340, 262),
  R("keemakarahi", "چکن قیمہ کڑاہی", "chicken qeema kaṛāhi", "Chicken Keema Karahi", 1400, 1240, 1340, 310),
  R("chickenkarahi", "چکن کڑاہی", "chicken kaṛāhi", "Chicken Karahi", 1100, 1265, 1340, 403),
  R("makhni", "چکن مکھنی کڑاہی بون لیس", "chicken makhni kaṛāhi boneless", "Boneless Butter Karahi", 1400, 1175, 1340, 494),
  R("achari", "چکن اچاری کڑاہی بون لیس", "chicken achāri kaṛāhi boneless", "Boneless Pickle Karahi", 1400, 1165, 1340, 588),
  R("muttonbbq", "مٹن باربی کیو", "mutton BBQ", "Mutton BBQ", 2100, 1235, 1336, 740),
  R("muttonkebab", "مٹن کباب فی درجن", "mutton kabāb fi darjan", "Mutton Kebab (dozen)", 1800, 1205, 1336, 787),
  R("chickenkebab", "چکن کباب فی درجن", "chicken kabāb fi darjan", "Chicken Kebab (dozen)", 1200, 1205, 1336, 835),
  R("chickenpiece", "چکن پیس", "chicken piece", "Chicken Piece", 250, 1270, 1336, 882),
  R("boti", "چکن بوٹی فی سیخ", "chicken boṭi fi seekh", "Chicken Boti (skewer)", 110, 1235, 1336, 928),
  R("malaiboti", "ملائی بوٹی", "malāi boṭi", "Malai Boti", 150, 1275, 1336, 1020),
  R("fishbbq", "فش باربی کیو", "fish BBQ", "Fish BBQ", 1600, 1255, 1340, 1115),
  R("fishpakora", "فش فرائی پکوڑہ", "fish fry pakora", "Fried Fish Pakora", 1500, 1245, 1340, 1218),
  R("muttonkk", "مٹن کباب کڑاہی", "mutton kabāb kaṛāhi", "Mutton Kebab Karahi", 2200, 1652, 1752, 268),
  R("whitemutton", "وائٹ مٹن کڑاہی", "white mutton kaṛāhi", "White Mutton Karahi", 2300, 1650, 1752, 352),
  R("muttonkarahi", "مٹن کڑاہی", "mutton kaṛāhi", "Mutton Karahi", 2000, 1675, 1752, 506),
  R("muttonkeema", "مٹن قیمہ کڑاہی", "mutton qeema kaṛāhi", "Mutton Keema Karahi", 2500, 1660, 1752, 580),
  R("muttonboneless", "مٹن بون لیس", "mutton boneless", "Boneless Mutton", 2600, 1665, 1752, 660),
  R("muttonachari", "مٹن اچاری", "mutton achāri", "Mutton Achari", 2100, 1665, 1752, 737),
  R("beefkarahi", "بیف کڑاہی بون لیس", "beef kaṛāhi boneless", "Boneless Beef Karahi", 1400, 1625, 1752, 950),
  R("pulao", "کابلی پلاؤ فی پلیٹ", "kābuli pulāo", "Kabuli Pulao", 300, 1640, 1752, 1120),
  R("sabzi", "سبزی فی پلیٹ", "sabzi fi plate", "Vegetables", 120, 1655, 1752, 1210),
  section(0, "سپیشل ڈشز", "Special Dishes", 112, 94, 218, 26),
  section(0, "ڈرنکس", "Beverages", 112, 448, 224, 26),
  section(0, "ناشتہ", "Breakfast", 507, 92, 224, 26),
  section(0, "ایڈ آنز", "Add-ons", 507, 545, 224, 26),
  section(0, "ڈیزرٹ", "Dessert", 507, 822, 224, 26),
  section(1, "چکن", "Chicken", 112, 1271, 224, 26),
  section(1, "مٹن", "Mutton", 507, 1278, 212, 26),
  section(1, "باربی کیو", "BBQ", 112, 1750, 224, 26),
  section(1, "بیف", "Beef", 507, 1952, 212, 26),
  section(1, "مچھلی", "Fish", 112, 2128, 218, 26),
];

export const MORE_MENUS: MenuDef[] = [
  { id: "urdu", name: "Desi Ghee Karahi House", place: "Lahore", cuisine: "Pakistani", lang: "ur", langPair: "اردو → EN", image: urduAsset.url, w: 815, h: 2360, pages: [{ label: "Special · Breakfast · Drinks", y0: 0, y1: 1180, printed: 1 }, { label: "Chicken · BBQ · Mutton · Beef", y0: 1180, y1: 2360, printed: 2 }], dishes: URDU, identity: "urdu", overlay: "english", note: "Spiral two-page spread — left page, then right" },
  { id: "sohag", name: "Abnaa Sohag", place: "Cairo", cuisine: "Egyptian", lang: "ar", langPair: "عربي → EN", image: sohagAsset.url, w: 375, h: 533, pages: [{ label: "Pizza & feteer", y0: 150, y1: 450 }], dishes: SOHAG, identity: "sohag", overlay: "english", note: "Italian pizza & Egyptian feteer" },
  { id: "manakish", name: "Manakish Bakery", place: "Damascus", cuisine: "Levantine", lang: "ar", langPair: "عربي → EN", image: manakishAsset.url, w: 640, h: 960, pages: [{ label: "Pastries, mains & sweets", y0: 330, y1: 730 }], dishes: MANAKISH, identity: "manakish", overlay: "english", note: "Calzones, pastries & sweets" },
  { id: "gulf", name: "Family Kitchen", place: "Manama", cuisine: "Gulf", lang: "ar", langPair: "عربي → EN", image: gulfAsset.url, w: 347, h: 450, pages: [{ label: "Drinks & curries", y0: 0, y1: 150 }], dishes: GULF, headings: [{ page: 0, local: "المشروبات", english: "Drinks", box: { x: 120, y: 1, w: 40, h: 9 } }, { page: 0, local: "الصالونات (كاري)", english: "Curries", box: { x: 286, y: 53, w: 42, h: 9 } }], identity: "gulf", overlay: "english", note: "Juices & curries — tiny print, zoomed" },
  { id: "yemeni", name: "Yemeni Breakfast", place: "Sana'a", cuisine: "Yemeni", lang: "ar", langPair: "عربي → EN", image: yemeniAsset.url, w: 1000, h: 1196, pages: [{ label: "Breakfast · sizzling plates", y0: 40, y1: 640 }, { label: "Breakfast · breads & beans", y0: 640, y1: 1196 }], dishes: YEMENI, identity: "yemeni", overlay: "english", note: "Arabic breakfast menu, translated" },
];
