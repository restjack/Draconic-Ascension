> **Approved by Eli**: every recommendation taken (costly options left for Eli).

# Job 08 plan: portal snapshots

Brief: `docs/jobs/08-snapshots.md`. Spec: the Pedestal item in `docs/DESIGN-BACKLOG.md` (snapshot per player, stored on
the client; the first one taken automatically when the point is saved; Refresh retakes it on the next visit; ideas:
6-face cubemap, day/night tint, "stale" badge). Hooks left by jobs 06 and 07: `PointPicture.get` / `captured`, the
reserved Settings cells, the Refresh place, the "Retake picture" button, `TabletPortals.TPortal.pointId`, UUID keys.

## 1. How a picture is taken (26.1 research, checked with javap and the merged sources)

- **Vanilla already does this.** `GameRenderer.render` calls `tryTakeScreenshotIfNeeded()` right after
  `renderLevel()`, and `takeAutoScreenshot` grabs the world icon with
  `Screenshot.takeScreenshot(mainRenderTarget, Consumer<NativeImage>)` once `levelRenderer.countRenderedSections() > 10
  && hasRenderedAllSections()`, then crops and `NativeImage.resizeSubRectTo(...)` to 64x64 on `Util.ioPool()` and
  writes the PNG there. We copy that pattern.
- **When in the frame:** NeoForge's `RenderLevelStageEvent.AfterLevel` is posted in `GameRenderer.renderLevel`
  (line 742 of the patched source) after the level's frame graph has run and **before** the hand, the screen effects
  and the GUI. A grab there holds the world only: no hand, no HUD, no open screen, no menu blur.
- **No second render.** The picture is the player's own view (they stand at the point, facing the saved yaw on
  arrival). An offscreen render from another camera would mean a second level frame graph pass, which 26.1 does not
  expose (render internals or mixins), and costs a whole extra frame.
- **Steps** (render thread only where the GPU is touched, file work on the IO pool):
  1. `AfterLevel`, when a capture is due and ready: `Screenshot.takeScreenshot(mc.getMainRenderTarget(), cb)`. This
     queues an async GPU to buffer copy (`CommandEncoder.copyTextureToBuffer`); the callback runs on the render thread
     a frame or two later with a full-size `NativeImage`.
  2. `Util.ioPool()`: crop the middle to 3:2, `resizeSubRectTo` to the picture size, write `<point>.png` (temp file,
     then move), close the full image.
  3. `mc.execute(...)` (render thread, between frames): `new DynamicTexture(label, scaled)` (uploads),
     `TextureManager.register(id, tex)`, update the index.
- **Loading:** `PointPicture.get` on a miss queues a read on the IO pool (`NativeImage.read`), then registers the
  texture on the render thread. It returns null until then (the icon shows meanwhile).
- **Unloading:** least recently used first, past the cap. `TextureManager.release(id)` only at `ClientTickEvent.Post`,
  never in the middle of a frame (a GUI draw extracted this frame still points at the texture view).
- **Drawing in screens:** `GuiGraphicsExtractor.blit(Identifier, x0, y0, x1, y1, u0, u1, v0, v1)` through
  `GuiRender.withExtraction`, UVs cropped so the picture covers the box (no stretching).
- **Drawing on the portal:** a block entity renderer for the portal cell (`PedestalPortalTile`, which has none today),
  `RenderTypes.entityCutout(id)`, full bright, one quad per face per cell.

## 2. Proposals for "Not decided yet"

1. **Size, format, disk.**
   - **192x128 PNG** (3:2), about 25-60 KB on disk, 96 KB of video memory each. Client config `width` 96-384
     (height = 2/3 of it), default 192.
   - Path: `<game dir>/draconicascension/pictures/<server key>/<point UUID>.png`, plus one `index.json` per server
     folder (taken, last seen, where the point was, sky darkness at capture, Refresh flag) and the "Show pictures" off
     list. Server key: `mp-` + 16 hex of SHA-256 of the server address, or `sp-` + 16 hex of the world folder's name
     (no addresses or world names in file names). Keyed by **point UUID alone**, so a pedestal and a synced tablet
     share the picture (07 plan, section 6).
   - **Caps:** 400 pictures per server, 64 MB for all servers; past either, the least recently seen go first
     (checked on joining and after each capture). **32 pictures loaded** at once (least recently drawn unloaded).
     All three in the client config.
2. **Drawing on the portal: a textured quad, no shader.**
   - Each portal cell knows its point, its owner and its place in the portal (column, row, width, height, which way
     the viewer looks), synced in the cell's update tag. The renderer draws the matching slice of the picture on both
     faces of the cell, just in front of Draconic's swirl (at 4/16 and 12/16 depth, 0.003 out), inset 1/16 on the
     portal's outer edges so the glowing rim still shows. Only on **open** portals (the loading pane stays dark),
     within the normal block entity range (64 blocks).
   - The picture is cropped from the middle to the portal's shape (Drake 3x3, Wyvern 3x3, Draconic 2x3, Chaotic 1x3,
     tablet 1x2, party 2x3).
   - **Cost:** 2 quads per cell, at most 30 cells per pedestal: nothing measurable. Capture: one async frame copy
     (about 15 MB at 1440p) and a PNG write off-thread, only on events (arrival, Capture, Retake), never per frame.
3. **Ideas:**
   - **6-face cubemap: no, left for Eli.** It needs 6 extra level renders from a moved camera per capture (a 26.1
     render path that isn't exposed: mixins into `LevelRenderer` / `GameRenderer`), a visible hitch each time
     (about 6 frames of work), 6x the disk and video memory, and a view-dependent shader on the portal.
   - **Day/night tint: yes** (free, a vertex colour). Store the sky darkness (`Level.getSkyDarken()`, 0-11) when the
     picture is taken; on the portal and in the screens, multiply by (1 - 0.6 x now/11) / (1 - 0.6 x then/11), clamped
     to 0.4-1, only when both the picture's dimension and the viewer's have a sky.
   - **"Stale" badge: yes** (free). A picture is **old** after 14 days (config `staleDays`, 0 = never) and **moved**
     when the point now is more than 2 blocks from where the picture was taken (or in another dimension). Both show
     a small amber badge and the age in the tooltip; **moved** also retakes on the next visit.

## 3. When pictures are taken

- **On the next arrival** through a pedestal or tablet portal at a point with **no picture**, with **Refresh** on,
  or **moved**. The server sends a small `picture_arrived` packet after the teleport (owner UUID, point UUID, the
  point's dimension and block, the landing). The client then waits **1.5 s**, and up to **10 s** for: first-person
  view, all chunk sections rendered (vanilla's world icon test), and the player still within **3 blocks** of the
  landing. Third-person or walking away: no picture this visit (the point stays "to take").
- **Tablet Capture:** the server's `info:captured:<id>` calls `PointPicture.captured` and the picture is taken at
  once where the player stands (the screen is open; the grab is before the GUI, so the screen is not in it).
- **Tablet "Retake picture":** the server finds the tablet's nearest point within **4 blocks** in this dimension and
  answers `info:retake:<id>`; the picture is retaken now. None near: "Stand at a saved point (4 blocks) to retake its
  picture."
- **Pedestal Points page "Refresh"** (51x14 at the reserved place, DX + 130, 86): marks the picked point; the next
  visit retakes. Click again to cancel. **Tablet Points page:** a click on the picture box does the same (its button
  row is full).
- Back and return portals have no point: no picture (Draconic's swirl as today).
- "Show pictures" off for a pedestal or tablet: its portals, picture boxes and wheel show icons and the swirl, and
  arrivals through it take no picture.

## 4. Files

New (package `picture/`):
- `picture/PictureRules.java`: pure: stale (old / moved), take on arrival, the arrival wait (wait / take / give up),
  cover crop, tint, portal cell UVs.
- `picture/PictureIndex.java`: pure: the per-server index (gson), eviction by count and bytes, the "loaded" LRU,
  the "Show pictures" off list.
- `picture/PictureFiles.java`: pure: server key, file names (a UUID or nothing: no path tricks).
- `picture/PictureNet.java`: the `picture_arrived` payload (server to client) and its sender.
- `picture/PictureConfig.java`: client config `draconicascension-pictures-client.toml`: `enabled`, `width`,
  `maxPerServer`, `maxDiskMB`, `maxLoaded`, `staleDays`, `onPortals`.
- `picture/client/PictureStore.java`: folders, index load / save (IO pool), textures, LRU, eviction.
- `picture/client/PictureCapture.java`: the arrival wait, the `AfterLevel` grab, the save pipeline.
- `picture/client/PortalPictureRenderer.java`: the portal cell's renderer.
- `picture/client/PictureClient.java`: registers the events, the packet handler and the renderer.
- `pedestal/PortalFace.java`: pure: which way a portal is looked at and each cell's column / row (server side).
- Tests: `PictureRulesTest`, `PictureIndexTest`, `PictureFilesTest`, `PortalFaceTest`.

Changed:
- `gadget/client/PointPicture.java`: returns its own `Pic` (texture id, size, age, stale, tint) instead of a BCore
  `Material`; `captured`, `retake`, `refresh`, `shown` / `setShown`, `draw(GuiRender, ...)`.
- `pedestal/PedestalPortalTile.java`: synced `pic`, `owner`, `col`, `row`, `w`, `h`, `look`; `picture(...)`.
- `pedestal/PedestalTile.java`: fills the cell's picture data on rise; sends `picture_arrived` after a trip.
- `tablet/TabletPortals.java`: the same for tablet portals (look from where the opener stood).
- `tablet/TabletService.java`: `retake` finds the nearest point.
- Screens: `PedestalPointsPage` (picture, badge, Refresh), `TabletPointsPage` (picture, click = Refresh),
  `TabletCapturePage` (view box shows the picture of the point you stand at, or the last capture; Retake on),
  `TabletBase` (`info:retake`), `PedestalSettingsPage` / `TabletSettingsPage` ("Show pictures" in the reserved
  cells), `PedestalWheelView` / `TabletWheelView` (picture in the centre, 40x26, text under it).
- `DraconicAscension.java` / `pedestal/Pedestals.java`: register the config, the packet and the client.
- Lang, guide pages (GuideME + Patchouli, pedestal and tablet), README, backlog note, STYLE-CHECK rows.

## 5. Clashes (with file:line)

1. `PointPicture.get` returns BCore's `Material` (`gadget/client/PointPicture.java:17`), an atlas sprite; a
   `DynamicTexture` is not on an atlas. **Fix:** our own small record.
2. The portal cell keeps only its pedestal and portal number (`pedestal/PedestalPortalTile.java:18-21`); the client
   can't tell which point a portal goes to. **Fix:** synced picture fields, set where the cell is placed
   (`PedestalTile.java:682`, `TabletPortals.java:346`), with `updateBlock()` so the client gets them at once.
3. The tablet's `retake` answers `info:later` (`tablet/TabletService.java:378-379`) and the button says "later"
   (`TabletCapturePage.java:55`). **Fix:** as section 3.
4. DA has no client config (every `registerConfig` is COMMON or SERVER). **Fix:** a new CLIENT file.
5. The spec says the first picture is taken "when the point is saved". Points added on the pedestal from a
   Dislocator or a team pedestal are saved while the player is somewhere else. **Fix:** those get their first
   picture on the first arrival; the tablet's Capture takes it at once.
6. The Evo Tweaks source is not on this machine (searched `/work`, `/config`, the Gradle caches). **Fix:** written
   fresh from vanilla's world-icon code; nothing downloaded, no Evo Tweaks dependency.
7. "Show pictures" sits on the pedestal's shared Settings page, but pictures are per player. **Fix:** the toggle is
   per player, stored on the client (see question 1); the tooltip says so.

## 6. Questions, each with the recommended answer

1. **"Show pictures": shared pedestal setting or per player?** Per player, on the client, per pedestal / tablet
   (default on). It changes nothing for anyone else.
2. **Retake on every visit?** No: only with no picture, Refresh, or a moved point. An old picture only gets the badge.
3. **Refresh with the pedestal far away:** marks the point, retaken on the next arrival; click again cancels.
4. **Tablet Retake:** now, at the tablet point within 4 blocks; otherwise a message.
5. **Picture while the portal is still loading?** No: the dark loading pane stays; the picture shows once open.
6. **Where on disk?** In the game folder (`draconicascension/pictures`), not `config/`, so pack updates never touch it.
7. **6-face cubemap?** Not now (cost above); listed for Eli.
8. **Third person?** Wait up to 10 s for first person, then skip this visit.

## 7. In-game checks for Eli (after step 2)

See the job report.
