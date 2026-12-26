package io.github.raghavsatyadev.tvfreedom.home

/**
 * ARGB stops for one theme mode: a three-stop diagonal base and two soft glows (the glow alpha is
 * its peak strength).
 */
data class A2uiGradientTones(
  val start: Long,
  val mid: Long,
  val end: Long,
  val glow1: Long,
  val glow2: Long,
)

/**
 * One curated backdrop. Glow centres ([x1], [y1]) and ([x2], [y2]) are fractions of the screen
 * size.
 */
data class A2uiGradient(
  val name: String,
  val dark: A2uiGradientTones,
  val light: A2uiGradientTones,
  val x1: Float,
  val y1: Float,
  val x2: Float,
  val y2: Float,
)

/**
 * Multi-stop backdrops based on the @lutzvis Gradient Archive palettes. Keep the values the same as
 * the phone app's design/A2uiGradients.kt. Bright palette stops are only used as weak glows, and
 * light mode uses pale tints, so the automatic text colours (also the muted one at 72 % alpha) keep
 * at least 4.5:1 contrast. Check the contrast again before making a glow stronger.
 */
object A2uiGradients {
  const val MID_STOP = 0.52f
  const val GLOW1_RADIUS = 0.56f
  const val GLOW2_RADIUS = 0.46f

  val BY_ID: Map<String, A2uiGradient> =
    mapOf(
      "sunset" to
        A2uiGradient(
          "Solar Ember",
          dark = A2uiGradientTones(0xFF37022C, 0xFF260126, 0xFF150128, 0x67E87142, 0x19F6AF57),
          light = A2uiGradientTones(0xFFFEF2E4, 0xFFFAE3D9, 0xFFFDF2EE, 0x3DF6C5B2, 0x33F9CD97),
          x1 = 0.74f,
          y1 = 0.22f,
          x2 = 0.92f,
          y2 = 0.7f,
        ),
      "ocean" to
        A2uiGradient(
          "Ocean Cyan",
          dark = A2uiGradientTones(0xFF0F294A, 0xFF0B203B, 0xFF071426, 0x5D2B7DC2, 0x4287D3F2),
          light = A2uiGradientTones(0xFFE7F6FC, 0xFFDDEAF5, 0xFFEEF5FA, 0x3DB7D3EA, 0x33A3DDF5),
          x1 = 0.22f,
          y1 = 0.22f,
          x2 = 0.88f,
          y2 = 0.82f,
        ),
      "forest" to
        A2uiGradient(
          "Botanical Lime",
          dark = A2uiGradientTones(0xFF0A3A21, 0xFF062817, 0xFF031A0E, 0x4B219F55, 0x1ED8FB95),
          light = A2uiGradientTones(0xFFE5FCB9, 0xFFD7EEE0, 0xFFEBF6F0, 0x3DABDBBE, 0x33D8FB95),
          x1 = 0.78f,
          y1 = 0.2f,
          x2 = 0.16f,
          y2 = 0.86f,
        ),
      "aurora_live" to
        A2uiGradient(
          "Aurora Sage",
          dark = A2uiGradientTones(0xFF14404B, 0xFF0F303A, 0xFF0A2029, 0x468466B6, 0x28A0E27E),
          light = A2uiGradientTones(0xFFE9F8E1, 0xFFEBE7F3, 0xFFF5F3F9, 0x3DD5CBE6, 0x33A9E58A),
          x1 = 0.2f,
          y1 = 0.2f,
          x2 = 0.8f,
          y2 = 0.26f,
        ),
      "midnight" to
        A2uiGradient(
          "Midnight Ice",
          dark = A2uiGradientTones(0xFF112369, 0xFF0D1A3D, 0xFF081026, 0x33CFE8F5, 0x7A40425D),
          light = A2uiGradientTones(0xFFF4F4F5, 0xFFD5EBF6, 0xFFEBF5FB, 0x3DCFE8F5, 0x33D5D5DB),
          x1 = 0.8f,
          y1 = 0.12f,
          x2 = 0.16f,
          y2 = 0.88f,
        ),
      "terracotta" to
        A2uiGradient(
          "Terracotta Dusk",
          dark = A2uiGradientTones(0xFF2C1456, 0xFF130B3C, 0xFF0C0726, 0x83CA5344, 0x2DEBAE39),
          light = A2uiGradientTones(0xFFFCF3E1, 0xFFF7E3E1, 0xFFFBF3F2, 0x3DEEC6C1, 0x33F3D08C),
          x1 = 0.76f,
          y1 = 0.18f,
          x2 = 0.96f,
          y2 = 0.6f,
        ),
      "ultraviolet" to
        A2uiGradient(
          "Ultraviolet Sunset",
          dark = A2uiGradientTones(0xFF451293, 0xFF1B076A, 0xFF10043F, 0x54DC88A2, 0x6BEB873C),
          light = A2uiGradientTones(0xFFFDF2EA, 0xFFF7E2E9, 0xFFFBF2F5, 0x3DEEC5D1, 0x33F7CDAD),
          x1 = 0.5f,
          y1 = 0.02f,
          x2 = 0.9f,
          y2 = 0.74f,
        ),
      "periwinkle" to
        A2uiGradient(
          "Periwinkle Slate",
          dark = A2uiGradientTones(0xFF2A3560, 0xFF3B3362, 0xFF1B1D38, 0x2A678FEE, 0x14B8DDFA),
          light = A2uiGradientTones(0xFFEAF5FE, 0xFFDFE7FB, 0xFFF0F4FD, 0x3DBECFF8, 0x33B8DDFA),
          x1 = 0.72f,
          y1 = 0.18f,
          x2 = 0.14f,
          y2 = 0.9f,
        ),
    )
}
