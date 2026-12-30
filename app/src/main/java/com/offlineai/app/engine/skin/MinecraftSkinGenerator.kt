package com.offlineai.app.engine.skin

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.random.Random

data class SkinBlueprint(
    val styleLabelFa: String,
    val skinTone: Int,
    val hairColor: Int,
    val eyeColor: Int,
    val primaryOutfit: Int,
    val secondaryAccent: Int,
    val pantsColor: Int,
    val bootsColor: Int,
    val hasHelmet: Boolean,
    val hasCrown: Boolean,
    val hasVisor: Boolean,
    val hasMask: Boolean,
    val hasBeard: Boolean,
    val hasHood: Boolean,
    val isArmor: Boolean,
    val isRobot: Boolean,
    val seed: Long
)

data class GeneratedSkinPixels(
    val width: Int,
    val height: Int,
    val argb: IntArray,
    val blueprint: SkinBlueprint
)

/**
 * 100% offline Minecraft 64x64 flat skin synthesizer (Mojang 1.8+ UV layout).
 * Pure pixel synthesis is JVM unit-testable with zero Android Bitmap dependency.
 */
object MinecraftSkinGenerator {

    const val SKIN_SIZE = 64

    fun parsePrompt(prompt: String, variantNonce: Int = 0): SkinBlueprint {
        val norm = prompt.lowercase()
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace('ة', 'ه')
            .trim()

        val seed = (norm.hashCode().toLong() * 31L) xor (variantNonce.toLong() * 9973L)
        val rng = Random(seed)

        val isKnight = containsAny(norm, "شوالیه", "زره", "جنگجو", "knight", "armor", "paladin", "سامورایی")
        val isNinja = containsAny(norm, "نینجا", "سایه", "قاتل", "ninja", "assassin", "shadow")
        val isCyber = containsAny(norm, "سایبر", "ربات", "فضا", "آینده", "cyber", "robot", "mech", "sci-fi", "neon", "نئون")
        val isAstro = containsAny(norm, "فضانورد", "astronaut", "space")
        val isWizard = containsAny(norm, "جادوگر", "شنل", "ساحر", "wizard", "mage", "magic")
        val isKing = containsAny(norm, "پادشاه", "ملکه", "تاج", "شاه", "king", "queen", "royal", "crown")
        val isHoodie = containsAny(norm, "هودی", "اسپرت", "کلاه", "hoodie", "street", "gamer", "گیمر")
        val isSuit = containsAny(norm, "کت", "رسمی", "کارآگاه", "suit", "tuxedo", "agent")

        val styleLabel = when {
            isAstro -> "فضانورد"
            isCyber -> "سایبرپانک"
            isNinja -> "نینجا"
            isKnight -> "شوالیه زره‌پوش"
            isWizard -> "جادوگر"
            isKing -> "سلطنتی"
            isSuit -> "رسمی"
            isHoodie -> "اسپرت / گیمر"
            else -> "کاراکتر اختصاصی"
        }

        val namedColors = extractMentionedColors(norm)
        val defaultPrimary = when {
            isAstro -> 0xFFE2E8F0.toInt()
            isNinja -> 0xFF181C28.toInt()
            isCyber -> 0xFF102247.toInt()
            isKnight -> 0xFF5B6B82.toInt()
            isWizard -> 0xFF4C1D95.toInt()
            isKing -> 0xFF7F1D1D.toInt()
            isSuit -> 0xFF1E293B.toInt()
            else -> paletteByIndex(abs(rng.nextInt()))
        }
        val defaultAccent = when {
            isAstro -> 0xFF38BDF8.toInt()
            isNinja -> 0xFFEF4444.toInt()
            isCyber -> 0xFF00E5C4.toInt()
            isKnight -> 0xFFF59E0B.toInt()
            isWizard -> 0xFFA855F7.toInt()
            isKing -> 0xFFFACC15.toInt()
            else -> 0xFF22D3EE.toInt()
        }

        val primary = namedColors.getOrNull(0) ?: defaultPrimary
        val accent = namedColors.getOrNull(1) ?: defaultAccent

        val skinTone = when {
            isCyber && containsAny(norm, "ربات", "robot", "آهن", "فلز") -> 0xFF94A3B8.toInt()
            containsAny(norm, "سبز", "کریپر", "زامبی", "creeper", "zombie", "orc") -> 0xFF4ADE80.toInt()
            containsAny(norm, "تیره پوست", "سبزه", "برنزه", "tan", "dark skin") -> 0xFFAD7451.toInt()
            containsAny(norm, "سفیدپوست", "پوست روشن", "pale", "light skin") -> 0xFFF8D6BE.toInt()
            else -> 0xFFECC19C.toInt()
        }

        val eyeColor = extractEyeColor(norm) ?: when {
            isCyber -> 0xFF00E5C4.toInt()
            isWizard -> 0xFFC084FC.toInt()
            isNinja -> 0xFFF87171.toInt()
            else -> 0xFF2563EB.toInt()
        }

        val hairColor = extractHairColor(norm) ?: when {
            isWizard -> 0xFFE2E8F0.toInt()
            isCyber -> 0xFF0F172A.toInt()
            else -> intArrayOf(0xFF2B1B12.toInt(), 0xFF1A1A24.toInt(), 0xFF6B3E26.toInt(), 0xFFD4A24C.toInt())[abs(rng.nextInt()) % 4]
        }

        val pants = darken(primary, 0.58f)
        val boots = darken(primary, 0.35f)

        return SkinBlueprint(
            styleLabelFa = styleLabel,
            skinTone = skinTone,
            hairColor = hairColor,
            eyeColor = eyeColor,
            primaryOutfit = primary,
            secondaryAccent = accent,
            pantsColor = pants,
            bootsColor = boots,
            hasHelmet = isKnight || isAstro || containsAny(norm, "کلاهخود", "helmet"),
            hasCrown = isKing || containsAny(norm, "تاج", "crown"),
            hasVisor = isCyber || isAstro || containsAny(norm, "ویزور", "عینک", "visor", "glasses", "sunglasses"),
            hasMask = isNinja || containsAny(norm, "ماسک", "نقاب", "mask"),
            hasBeard = containsAny(norm, "ریش", "سبیل", "beard"),
            hasHood = isHoodie || isWizard || isNinja || containsAny(norm, "هودی", "شنل", "کلاه", "hood"),
            isArmor = isKnight || isCyber || isAstro,
            isRobot = isCyber && containsAny(norm, "ربات", "robot", "mech"),
            seed = seed
        )
    }

    /**
     * Generates a valid 64x64 Minecraft skin pixel buffer following Mojang's official 1.8+ UV map.
     */
    fun generatePixels(prompt: String, variantNonce: Int = 0): GeneratedSkinPixels {
        val bp = parsePrompt(prompt, variantNonce)
        val buf = IntArray(SKIN_SIZE * SKIN_SIZE) { 0x00000000 }
        val rng = Random(bp.seed xor 0x5A17L)

        fun setPx(x: Int, y: Int, color: Int) {
            if (x in 0 until SKIN_SIZE && y in 0 until SKIN_SIZE) {
                buf[y * SKIN_SIZE + x] = color
            }
        }

        fun fillRect(x: Int, y: Int, w: Int, h: Int, baseColor: Int, noise: Int = 8) {
            for (dy in 0 until h) {
                for (dx in 0 until w) {
                    val delta = if (noise > 0) rng.nextInt(-noise, noise + 1) else 0
                    setPx(x + dx, y + dy, shade(baseColor, delta))
                }
            }
        }

        // =====================================================================
        // 1. HEAD BASE LAYER (8x8x8 cube mapped inside [0..31, 0..15])
        //    Top(8,0), Bottom(16,0), Right(0,8), Front(8,8), Left(16,8), Back(24,8)
        // =====================================================================
        fillRect(8, 0, 8, 8, bp.hairColor, 7)     // Head Top (hair)
        fillRect(16, 0, 8, 8, darken(bp.skinTone, 0.85f), 5) // Chin bottom
        fillRect(0, 8, 8, 8, bp.skinTone, 5)      // Right side
        fillRect(8, 8, 8, 8, bp.skinTone, 5)      // Front face
        fillRect(16, 8, 8, 8, bp.skinTone, 5)     // Left side
        fillRect(24, 8, 8, 8, bp.hairColor, 7)    // Back hair

        // Hair fringe & sideburns
        fillRect(8, 8, 8, 2, bp.hairColor, 7)
        setPx(8, 10, bp.hairColor)
        setPx(15, 10, bp.hairColor)
        fillRect(0, 8, 8, 3, bp.hairColor, 7)
        fillRect(0, 11, 3, 3, bp.hairColor, 6)
        fillRect(16, 8, 8, 3, bp.hairColor, 7)
        fillRect(21, 11, 3, 3, bp.hairColor, 6)

        // Eyes (2px wide at rows 11..12 on Front face [8..15, 8..15])
        val sclera = if (bp.isRobot) darken(bp.eyeColor, 0.5f) else 0xFFF8FAFC.toInt()
        setPx(9, 12, sclera); setPx(10, 12, bp.eyeColor)
        setPx(13, 12, bp.eyeColor); setPx(14, 12, sclera)
        // Eyebrows
        setPx(9, 11, darken(bp.hairColor, 0.8f)); setPx(10, 11, darken(bp.hairColor, 0.8f))
        setPx(13, 11, darken(bp.hairColor, 0.8f)); setPx(14, 11, darken(bp.hairColor, 0.8f))

        // Mouth / Beard / Ninja Mask
        if (bp.hasMask) {
            fillRect(8, 13, 8, 3, bp.primaryOutfit, 6)
            fillRect(0, 13, 8, 3, bp.primaryOutfit, 6)
            fillRect(16, 13, 8, 3, bp.primaryOutfit, 6)
            // Accent stripe on mask
            fillRect(10, 14, 4, 1, bp.secondaryAccent, 4)
        } else if (bp.hasBeard) {
            fillRect(9, 14, 6, 2, bp.hairColor, 6)
            setPx(11, 14, darken(bp.skinTone, 0.72f))
            setPx(12, 14, darken(bp.skinTone, 0.72f))
        } else {
            val mouth = darken(bp.skinTone, 0.76f)
            setPx(11, 14, mouth)
            setPx(12, 14, mouth)
        }

        // =====================================================================
        // 2. HEAD OVERLAY LAYER (Hat / Helmet / Crown / Visor at [32..63, 0..15])
        // =====================================================================
        if (bp.hasHelmet || bp.hasHood) {
            val coverColor = if (bp.hasHelmet) darken(bp.primaryOutfit, 0.92f) else bp.primaryOutfit
            fillRect(40, 0, 8, 8, coverColor, 7)      // Top
            fillRect(32, 8, 8, 8, coverColor, 7)      // Right
            fillRect(48, 8, 8, 8, coverColor, 7)      // Left
            fillRect(56, 8, 8, 8, coverColor, 7)      // Back
            // Front rim framing face
            fillRect(40, 8, 8, 2, coverColor, 6)
            fillRect(40, 10, 1, 6, coverColor, 6)
            fillRect(47, 10, 1, 6, coverColor, 6)
            // Accent trim
            fillRect(41, 8, 6, 1, bp.secondaryAccent, 4)
        }
        if (bp.hasVisor) {
            // Glowing neon visor across front eyes overlay
            fillRect(41, 11, 6, 2, bp.secondaryAccent, 6)
            setPx(41, 11, brighten(bp.secondaryAccent, 35))
            setPx(46, 11, brighten(bp.secondaryAccent, 35))
        }
        if (bp.hasCrown) {
            val gold = 0xFFFACC15.toInt()
            val gem = bp.secondaryAccent
            fillRect(40, 8, 8, 2, gold, 6)
            setPx(41, 7, gold); setPx(43, 7, gold); setPx(44, 7, gold); setPx(46, 7, gold)
            setPx(43, 9, gem); setPx(44, 9, gem)
            fillRect(32, 8, 8, 2, gold, 6)
            fillRect(48, 8, 8, 2, gold, 6)
            fillRect(56, 8, 8, 2, gold, 6)
        }

        // =====================================================================
        // 3. TORSO BASE (8x12x4 at [16..39, 16..31]) + JACKET OVERLAY ([16..39, 32..47])
        // =====================================================================
        fillRect(20, 16, 8, 4, darken(bp.primaryOutfit, 0.9f), 6)  // Top
        fillRect(28, 16, 8, 4, darken(bp.primaryOutfit, 0.7f), 6)  // Bottom
        fillRect(16, 20, 4, 12, darken(bp.primaryOutfit, 0.85f), 6) // Right side
        fillRect(20, 20, 8, 12, bp.primaryOutfit, 8)               // Front chest
        fillRect(28, 20, 4, 12, darken(bp.primaryOutfit, 0.85f), 6) // Left side
        fillRect(32, 20, 8, 12, darken(bp.primaryOutfit, 0.92f), 8) // Back

        // Chest emblem / core / belt detail
        fillRect(20, 30, 8, 2, bp.bootsColor, 4) // Belt front
        fillRect(32, 30, 8, 2, bp.bootsColor, 4) // Belt back
        setPx(23, 30, bp.secondaryAccent); setPx(24, 30, bp.secondaryAccent) // Buckle

        if (bp.isArmor) {
            // Armored chestplate + glowing emblem
            fillRect(21, 21, 6, 5, brighten(bp.primaryOutfit, 16), 5)
            fillRect(23, 22, 2, 3, bp.secondaryAccent, 3)
            fillRect(33, 21, 6, 8, bp.secondaryAccent, 6) // Cape / back emblem
        } else {
            // Jacket / hoodie zipper & collar
            fillRect(23, 20, 2, 10, bp.secondaryAccent, 4)
            fillRect(21, 20, 6, 2, brighten(bp.primaryOutfit, 14), 4)
            fillRect(34, 22, 4, 4, bp.secondaryAccent, 5)
        }

        // Torso overlay layer (collar / scarf / armor shoulder trim)
        fillRect(20, 36, 8, 2, bp.secondaryAccent, 5)
        fillRect(20, 46, 8, 2, bp.bootsColor, 4)

        // =====================================================================
        // 4. ARMS (Right arm [40..55, 16..31], Left arm [32..47, 48..63])
        // =====================================================================
        fun drawArm(baseX: Int, baseY: Int, overlayX: Int, overlayY: Int) {
            fillRect(baseX + 4, baseY, 4, 4, bp.primaryOutfit, 6)      // Shoulder top
            fillRect(baseX + 8, baseY, 4, 4, bp.skinTone, 4)           // Hand bottom
            // Sleeve (top 8px) + forearm/hand (bottom 4px)
            fillRect(baseX, baseY + 4, 16, 8, bp.primaryOutfit, 7)
            fillRect(baseX, baseY + 12, 16, 4, if (bp.isArmor) bp.bootsColor else bp.skinTone, 5)
            // Cuff accent on overlay layer
            fillRect(overlayX, overlayY + 10, 16, 2, bp.secondaryAccent, 4)
            if (bp.isArmor) {
                fillRect(overlayX, overlayY + 4, 16, 3, brighten(bp.primaryOutfit, 18), 5)
            }
        }
        drawArm(40, 16, 40, 32)
        drawArm(32, 48, 48, 48)

        // =====================================================================
        // 5. LEGS (Right leg [0..15, 16..31], Left leg [16..31, 48..63])
        // =====================================================================
        fun drawLeg(baseX: Int, baseY: Int, overlayX: Int, overlayY: Int) {
            fillRect(baseX + 4, baseY, 4, 4, bp.pantsColor, 5)        // Top
            fillRect(baseX + 8, baseY, 4, 4, bp.bootsColor, 4)        // Sole
            fillRect(baseX, baseY + 4, 16, 8, bp.pantsColor, 7)       // Trousers
            fillRect(baseX, baseY + 12, 16, 4, bp.bootsColor, 6)      // Boots
            // Boot trim on overlay layer
            fillRect(overlayX, overlayY + 12, 16, 1, bp.secondaryAccent, 3)
        }
        drawLeg(0, 16, 0, 32)
        drawLeg(16, 48, 0, 48)

        return GeneratedSkinPixels(SKIN_SIZE, SKIN_SIZE, buf, bp)
    }

    fun toFlatBitmap(pixels: GeneratedSkinPixels): Bitmap {
        return Bitmap.createBitmap(pixels.argb, pixels.width, pixels.height, Bitmap.Config.ARGB_8888)
    }

    /**
     * Composes a crisp nearest-neighbor Front + Back character preview bitmap (36x34 logical pixels)
     * directly from any 64x64 Minecraft skin texture so users see their actual character immediately.
     */
    fun composeCharacterPreview(skin64: Bitmap): Bitmap {
        val outW = 36
        val outH = 34
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)

        fun blit(srcX: Int, srcY: Int, w: Int, h: Int, dstX: Int, dstY: Int) {
            for (dy in 0 until h) {
                for (dx in 0 until w) {
                    val sx = srcX + dx
                    val sy = srcY + dy
                    if (sx in 0 until skin64.width && sy in 0 until skin64.height) {
                        val px = skin64.getPixel(sx, sy)
                        if ((px ushr 24) > 128) {
                            out.setPixel(dstX + dx, dstY + dy, px)
                        }
                    }
                }
            }
        }

        // FRONT VIEW (left half: x=1..16)
        blit(8, 8, 8, 8, 5, 1)       // Head front
        blit(40, 8, 8, 8, 5, 1)      // Hat front
        blit(20, 20, 8, 12, 5, 9)    // Torso front
        blit(20, 36, 8, 12, 5, 9)    // Jacket front
        blit(44, 20, 4, 12, 1, 9)    // Right arm front
        blit(44, 36, 4, 12, 1, 9)    // Right sleeve
        blit(36, 52, 4, 12, 13, 9)   // Left arm front
        blit(52, 52, 4, 12, 13, 9)   // Left sleeve
        blit(4, 20, 4, 12, 5, 21)    // Right leg front
        blit(4, 36, 4, 12, 5, 21)    // Right pant
        blit(20, 52, 4, 12, 9, 21)   // Left leg front
        blit(4, 52, 4, 12, 9, 21)    // Left pant

        // BACK VIEW (right half: x=19..34)
        blit(24, 8, 8, 8, 23, 1)     // Head back
        blit(56, 8, 8, 8, 23, 1)     // Hat back
        blit(32, 20, 8, 12, 23, 9)   // Torso back
        blit(32, 36, 8, 12, 23, 9)   // Jacket back
        blit(52, 20, 4, 12, 31, 9)   // Right arm back
        blit(52, 36, 4, 12, 31, 9)   // Right sleeve back
        blit(44, 52, 4, 12, 19, 9)   // Left arm back
        blit(60, 52, 4, 12, 19, 9)   // Left sleeve back
        blit(12, 20, 4, 12, 27, 21)  // Right leg back
        blit(12, 36, 4, 12, 27, 21)
        blit(28, 52, 4, 12, 23, 21)  // Left leg back
        blit(12, 52, 4, 12, 23, 21)

        return out
    }

    fun saveInternalPng(context: Context, bitmap: Bitmap): File {
        val dir = File(context.filesDir, "skins").apply { mkdirs() }
        val file = File(dir, "shardy_skin_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return file
    }

    /**
     * Exports the 64x64 PNG directly into public Pictures/ShardySkins so Minecraft can import it directly.
     */
    fun exportToGallery(context: Context, bitmap: Bitmap): Boolean {
        val filename = "Shardy_MC_Skin_${System.currentTimeMillis()}.png"
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ShardySkins")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return false
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: return false
                true
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "ShardySkins")
                dir.mkdirs()
                FileOutputStream(File(dir, filename)).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                true
            }
        }.getOrDefault(false)
    }

    private fun containsAny(text: String, vararg terms: String): Boolean =
        terms.any { text.contains(it) }

    private fun extractMentionedColors(norm: String): List<Int> {
        val map = listOf(
            listOf("فیروزه", "فیروزه‌ای", "cyan", "turquoise", "aqua") to 0xFF00E5C4.toInt(),
            listOf("بنفش", "ارغوانی", "purple", "violet") to 0xFF8B5CF6.toInt(),
            listOf("سرمه‌ای", "سرمه", "navy") to 0xFF1E3A8A.toInt(),
            listOf("آبی", "blue") to 0xFF2563EB.toInt(),
            listOf("قرمز", "سرخ", "red", "crimson") to 0xFFDC2626.toInt(),
            listOf("سبز", "زمردی", "green", "emerald") to 0xFF16A34A.toInt(),
            listOf("طلایی", "زرد", "gold", "yellow") to 0xFFEAB308.toInt(),
            listOf("مشکی", "سیاه", "black", "dark") to 0xFF181C26.toInt(),
            listOf("سفید", "برفی", "white", "snow") to 0xFFE2E8F0.toInt(),
            listOf("نارنجی", "orange", "آتش", "fire") to 0xFFEA580C.toInt(),
            listOf("صورتی", "pink", "magenta") to 0xFFEC4899.toInt(),
            listOf("خاکستری", "نقره‌ای", "gray", "silver") to 0xFF64748B.toInt(),
            listOf("قهوه‌ای", "brown") to 0xFF78350F.toInt()
        )
        val found = mutableListOf<Int>()
        for ((keys, color) in map) {
            if (keys.any { norm.contains(it) }) found.add(color)
        }
        return found
    }

    private fun extractEyeColor(norm: String): Int? = when {
        containsAny(norm, "چشم فیروزه", "چشمان فیروزه", "cyan eye") -> 0xFF00E5C4.toInt()
        containsAny(norm, "چشم قرمز", "چشمان قرمز", "red eye") -> 0xFFEF4444.toInt()
        containsAny(norm, "چشم سبز", "چشمان سبز", "green eye") -> 0xFF22C55E.toInt()
        containsAny(norm, "چشم بنفش", "چشمان بنفش", "purple eye") -> 0xFFA855F7.toInt()
        containsAny(norm, "چشم طلایی", "چشم زرد", "gold eye") -> 0xFFFACC15.toInt()
        containsAny(norm, "چشم آبی", "چشمان آبی", "blue eye") -> 0xFF38BDF8.toInt()
        else -> null
    }

    private fun extractHairColor(norm: String): Int? = when {
        containsAny(norm, "مو سفید", "موی سفید", "white hair") -> 0xFFF1F5F9.toInt()
        containsAny(norm, "مو زرد", "مو طلایی", "بلوند", "blonde") -> 0xFFEAB308.toInt()
        containsAny(norm, "مو قرمز", "red hair") -> 0xFFB91C1C.toInt()
        containsAny(norm, "مو آبی", "blue hair") -> 0xFF0284C7.toInt()
        containsAny(norm, "مو بنفش", "purple hair") -> 0xFF7C3AED.toInt()
        containsAny(norm, "مو مشکی", "موی مشکی", "black hair") -> 0xFF141824.toInt()
        containsAny(norm, "مو قهوه‌ای", "brown hair") -> 0xFF5C3A21.toInt()
        else -> null
    }

    private fun paletteByIndex(idx: Int): Int {
        val list = intArrayOf(
            0xFF1D4ED8.toInt(), 0xFF0F766E.toInt(), 0xFF6D28D9.toInt(),
            0xFFBE123C.toInt(), 0xFF15803D.toInt(), 0xFFB45309.toInt()
        )
        return list[idx % list.size]
    }

    private fun shade(argb: Int, delta: Int): Int {
        val a = (argb ushr 24) and 0xFF
        val r = (((argb ushr 16) and 0xFF) + delta).coerceIn(0, 255)
        val g = (((argb ushr 8) and 0xFF) + delta).coerceIn(0, 255)
        val b = ((argb and 0xFF) + delta).coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun brighten(argb: Int, amount: Int): Int = shade(argb, amount)

    private fun darken(argb: Int, factor: Float): Int {
        val a = (argb ushr 24) and 0xFF
        val r = (((argb ushr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = (((argb ushr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((argb and 0xFF) * factor).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}
