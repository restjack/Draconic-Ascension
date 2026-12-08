/**
 * Shared screen parts for DA screens (UI review, #65; package made in #144). Sits next to
 * {@link dev.restjack.draconicascension.ScreenKit}, which keeps the theme / info / loading helpers.
 * <p>
 * Rules for this package:
 * <ul>
 *     <li>One class per part, in its own file, so sessions can build different parts at the same time.</li>
 *     <li>Each class starts with a short doc comment that names its issue ({@code #86}, ...). {@code UiPackageTest}
 *     checks this.</li>
 *     <li>Look and words come from {@code docs/ui/STYLE-GUIDE.md}. A part that changes the guide updates it in the
 *     same PR.</li>
 *     <li>Plain-Java parts (number format, break times, mode tables) must not touch client classes: blocks and the
 *     server use them too, and unit tests can only load plain Java. Drawing parts are client only.</li>
 *     <li>Brandon's Core screens ({@code ModularGui}) and plain vanilla screens both use these parts. A drawing part
 *     may offer both kinds; build the kind the first screen needs.</li>
 * </ul>
 * Which part lives where: the "Shared parts" table in {@code docs/ui/UI-REVIEW-2026-12.md}.
 */
package dev.restjack.draconicascension.ui;
