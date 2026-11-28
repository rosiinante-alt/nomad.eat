<!-- LOVABLE:BEGIN -->
> [!IMPORTANT]
> This project is connected to [Lovable](https://lovable.dev). Avoid rewriting
> published git history — force pushing, or rebasing/amending/squashing commits
> that are already pushed — as it rewrites history on Lovable's side and the
> user will likely lose their project history.
>
> Commits you push to the connected branch sync back to Lovable and show up in
> the editor, so keep the branch in a working state.

## What Lovable manages

Rules outside this block are the project's own. Change the pieces below in
Lovable, not by hand. With the [Lovable MCP](https://mcp.lovable.dev)
connected, `send_message` asks Lovable to do it; otherwise ask the user to
use the editor.

- **Database.** Do not add or edit `supabase/migrations/` or `drizzle/`.
  Ask Lovable to change the schema.
- **Generated files.** Do not edit a file whose header says it is automatically
  generated.
- **AI gateway.** Keep model calls on Lovable's gateway, and keep
  `LOVABLE_API_KEY` out of browser code.
- **Connectors.** Lovable provides native connectors. `list_connectors` shows
  which are enabled; `add_connector` only returns the dashboard link. When a
  connector is enabled, calls go through the connector gateway and need
  `LOVABLE_API_KEY`. When Lovable does not provide one, users can bring their
  own key and store it in Secrets.
- **Secrets.** Lovable manages them. Do not put secret values in the repo.
<!-- LOVABLE:END -->

## Project rules
- Theme is fixed to Parisian Bistro via `data-style="paris"` on `<html>`; StyleSwitcher is no longer mounted. Why: user chose this theme.
- Menus live as data in `src/nomayd/menus.ts` (image, pages, dish pixel boxes, identity, language). Why: adding a menu should need no UI code.
- Each menu's overlay look comes from an `.ident-<identity>` class in `src/styles.css` read by the `overlay-pill` utility. Why: keeps every menu's own visual identity in tokens.
- All interaction feedback goes through `feel.*` in `src/nomayd/sound.ts`; the mute toggle silences only Web Audio effects, never haptics or the spoken order. Why: users mute in quiet restaurants but keep tactile feel.
- Onboarding, journal meta and removed menus persist in localStorage, read in useEffect. Why: avoids hydration mismatch; no accounts yet.
- Menu pages may carry `printed` (the page number printed on the menu); `orientPages` orders pages by it and remaps dishes. A photographed two-page spread is cut into two separate pages stacked vertically in one image (left page first). Why: page turns follow the menu's own numbering and spreads swipe page by page.
- Overlay look per dish/menu comes from a `VisualProfile` (src/nomayd/visual.ts) the decoder returns; missing colours are sampled client-side from the photo, then fall back to `.ident-*` tokens. Why: backend can drive exact paper/ink matching without UI code.
- Dishes with several printed options use `variants`; cart and selection keys are `dishId|variantId` resolved by `resolveKey`. Why: one menu line, several prices.
- User settings live in `src/nomayd/settings.ts` (localStorage + useSyncExternalStore). Why: hydration-safe, mirrors Android DataStore.
- The speak screen gets its items passed directly and memoises its segments. Why: hold-to-speak must not wait on cart state, and re-renders must not restart speech.
- Menu section titles live in `MenuDef.headings`; they render translated but are never selectable or ordered. Why: headings help reading, not ordering.
- Order totals and the allergy phrase come from `src/nomayd/order.ts` (`orderTotal`, `allergySegment`). Why: one place for price maths and safety wording.
- Default theme is light; dark only when chosen. Why: OS dark mode made the bistro look unexpected.
- Section titles arrive as decoder entries with no price; `splitEntries` in `src/nomayd/headings.ts` moves them into `headings` (explicit `kind` wins over the word list). Why: the backend reports all text blocks and the UI decides what is orderable.
- The connection badge reads `useConnection()` from `src/nomayd/connection.ts`; a backend calls `setConnection({mode, label?})` to override auto-detection. Why: badge wording must be configurable without UI changes.
- List view groups dishes under the nearest section title above them (`groupByHeading` in src/routes/index.tsx). Why: menus read by category, not page order.
- Onboarding allergy choices write straight to Settings (`allergens`, `allergyPrompt`); the demo speaks in segments with karaoke highlight. Why: one source of truth for safety preferences.
