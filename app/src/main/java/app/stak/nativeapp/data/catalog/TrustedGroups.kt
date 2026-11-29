package app.stak.nativeapp.data.catalog

/**
 * Release-group quality, generated from the TRaSH Guides Radarr custom formats.
 *
 * Source (fetched 2026-11-30):
 *  - https://github.com/TRaSH-Guides/Guides/blob/master/docs/json/radarr/cf/remux-tier-01.json (and 02, 03)
 *  - https://github.com/TRaSH-Guides/Guides/blob/master/docs/json/radarr/cf/uhd-bluray-tier-01.json (and 02, 03)
 *  - https://github.com/TRaSH-Guides/Guides/blob/master/docs/json/radarr/cf/hd-bluray-tier-01.json (and 02, 03)
 *  - https://github.com/TRaSH-Guides/Guides/blob/master/docs/json/radarr/cf/web-tier-01.json (and 02, 03)
 *  - https://github.com/TRaSH-Guides/Guides/blob/master/docs/json/radarr/cf/lq.json
 *
 * The table is static on purpose: the app never calls TRaSH at runtime. Regenerate it when the
 * guides change, and keep the test that pins a few well-known groups green.
 *
 * Facts are priors, not measurements: a trusted group still has to pass the format and size
 * checks, and an unknown group is never hidden - only scored lower.
 */
enum class GroupCategory { REMUX, UHD_BLURAY, HD_BLURAY, WEB }

data class TrashGroup(val category: GroupCategory, val tier: Int)

private fun normalizeGroup(raw: String): String = raw.lowercase().replace(Regex("[^a-z0-9]"), "")

private fun groupNames(names: String): List<String> =
    names.split(',')
        .flatMap { it.split('|') }
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { normalizeGroup(it) }

/** Category to normalised group name to tier (1 = best). A group may appear in several categories. */
private val TRASH_BY_CATEGORY: Map<GroupCategory, Map<String, Int>> = run {
    val builder = mutableMapOf<GroupCategory, MutableMap<String, Int>>()
    fun add(category: GroupCategory, tier: Int, names: String) {
        val rows = builder.getOrPut(category) { linkedMapOf() }
        groupNames(names).forEach { if (!rows.containsKey(it)) rows[it] = tier }
    }

    add(GroupCategory.REMUX, 1, "3L, ATELiER, BiZKiT, BLURANiUM, BMF, CiNEPHiLES, FraMeSToR, PiRAMiDHEAD, PmP, WiLDCAT, ZQ")
    add(GroupCategory.REMUX, 2, "NCmt, playBD, SiCFoI, SURFINBIRD, TEPES")
    add(GroupCategory.REMUX, 3, "12GaugeShotgun, decibeL, EPSiLON, HiFi, iFT, KRaLiMaRKo, NTb, PTP, SumVision, TOA, TRiToN")

    add(GroupCategory.UHD_BLURAY, 1, "CtrlHD, MainFrame, DON, W4NK3R")
    add(GroupCategory.UHD_BLURAY, 2, "HiDt, HQMUX, RandomBytes, SoLaR")
    add(GroupCategory.UHD_BLURAY, 3, "BHDStudio, hallowed, HONE, PTer, SPHD, WEBDV")

    add(GroupCategory.HD_BLURAY, 1, "ATELiER, BBQ, BMF, c0kE, Chotab, CRiSC, CtrlHD, D-Z0N3, Dariush, decibeL, DON, EbP, EDPH, Geek, LolHD, NCmt, PTer, TayTO, TDD, TnP, VietHD, ZQ, ZoroSenpai")
    add(GroupCategory.HD_BLURAY, 2, "EA, HiDt, HiSD, iFT, NTb, QOQ, SA89, sbR, SoLaR")
    add(GroupCategory.HD_BLURAY, 3, "BHDStudio, hallowed, HiFi, HONE, LoRD, playHD, SPHD, W4NK3R")

    add(GroupCategory.WEB, 1, "ABBIE, AJP69, APEX|PAXA|PEXA|XEPA, BLUTONiUM, BYNDR, CMRG, CRFW, CRUD, FLUX, GNOME, HONE, KiNGS, Kitsune, MADSKY, NOSiViD, NTb, NTG, RAWR, SiC, TEPES, TheFarm, ZoroSenpai")
    add(GroupCategory.WEB, 2, "dB, Flights, MiU, monkee, MZABI, PHOENiX, playWEB, SbR, SMURF, TOMMY, XEBEC|4KBEC|CEBEX")
    add(GroupCategory.WEB, 3, "BLOOM, Dooky, FIEND, GNOMiSSiON, NINJACENTRAL, NPMS, ROCCaT, SiGMA, SLiGNOME, SwAgLaNdEr")

    builder.mapValues { (_, rows) -> rows.toMap() }
}

/**
 * TRaSH "LQ" (unwanted) groups. Present here as a demotion, never as a hidden result: the owner
 * asked for resolution-first ordering, and a 2160p WEB-DL from a low-quality group may still be
 * the only 2160p release for a title.
 */
private val TRASH_LQ: Set<String> = groupNames(
    "126811, 41RGB, 4K4U, AOC, AROMA, aXXo, AZAZE, BARC0DE, BAUCKLEY, BdC, beAst, BTM, C1NEM4, C4K, " +
        "CDDHD, CHAOS, CHD, CiNE, CLEANUP, COLLECTiVE, CREATiVE24, CrEwSaDe, CTFOH, d3g, DDR, DNL, DRX, E, " +
        "EPiC, EuReKA, FaNGDiNG0, Feranki1980, FGT, FMD, FRDS, FS, FZHD, GalaxyRG, GHD, GPTHD, HDHUB4U, HDT, " +
        "HDTime, HDWinG, iNTENSO, iPlanet, iVy, JFF, KC, KiNGDOM, KIRA, L0SERNIGHT, LAMA, Leffe, Liber8, LiGaS, " +
        "LUCY, MarkII, MeGusta, Mesc, mHD, mSD, MTeam|MT, MySiLU, NhaNc3, nHD, nikt0, nSD, OFT, PATOMiEL, " +
        "PRODJi, PSA, PTNK, RARBG, RBB, RDN, Rifftrax, RU4HD, SANTi, Scene, SHD, ShieldBearer, STUTTERSHIT, " +
        "SUNSCREEN, SyncUP, TBS, TEKNO3D, Tigole, TIKO, WAF, WiKi, x0r, YIFY, Zeus"
).toSet()

/** The TRaSH tier for a group inside one category, when the guides know it. */
fun trashTier(group: String?, category: GroupCategory): Int? =
    group?.let { TRASH_BY_CATEGORY[category]?.get(normalizeGroup(it)) }

/** The best (lowest number) TRaSH entry for a group across categories, for display. */
fun trashGroup(group: String?): TrashGroup? {
    val key = group?.let { normalizeGroup(it) } ?: return null
    return TRASH_BY_CATEGORY.entries
        .mapNotNull { (category, rows) -> rows[key]?.let { TrashGroup(category, it) } }
        .minByOrNull { it.tier }
}

/** True for a release group the TRaSH guides list as low quality. */
fun isTrashLq(group: String?): Boolean = group != null && normalizeGroup(group) in TRASH_LQ
