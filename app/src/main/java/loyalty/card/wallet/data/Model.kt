package loyalty.card.wallet.data

import kotlinx.serialization.Serializable

/** Bump when the on-disk or backup structure changes incompatibly. */
const val SCHEMA_VERSION = 1

/** ISO/IEC 7810 ID-1 (credit card) width / height. */
const val CARD_RATIO = 85.6f / 53.98f

/** Corner radius / width ratio (~16dp on a 360dp card, scaling down proportionally). */
const val CARD_CORNER_RATIO = 16f / 360f

const val DEFAULT_CARD_COLOR = 0xFF37474FL

const val DEFAULT_CARD_EFFECT_STRENGTH = 50

@Serializable
enum class CardStyle {
    SOLID,
    GRADIENT,
    GLOW,
    PILL,
    RINGS,
    STRIPE,
}

data class CardAppearance(
    val color: Long = DEFAULT_CARD_COLOR,
    val style: CardStyle = CardStyle.GRADIENT,
    val accentColor: Long? = null,
    val effectStrength: Int = DEFAULT_CARD_EFFECT_STRENGTH,
)

@Serializable
enum class BackgroundType {
    AUTO,
    COLOR,
    BLUR,
}

@Serializable
enum class BlurMethod {
    /** Whole image downscaled, blurred and stretched behind the card. */
    SCALED,

    /** Edge strips of the image blurred and stretched into the empty bands. */
    EDGE_STRETCH,
}

/** Editor parameters of a photo; all coordinates are normalized to 0..1. */
@Serializable
data class PhotoEdit(
    /** Perspective quad TL, TR, BR, BL as [x0, y0, x1, y1, ...]; empty = full image. */
    val quad: List<Float> = emptyList(),
    /** Crop rect in the perspective-corrected image as [left, top, right, bottom]; empty = full. */
    val crop: List<Float> = emptyList(),
    val background: Background = Background(),
) {
    val isDefault: Boolean get() = quad.isEmpty() && crop.isEmpty() && background == Background()
}

@Serializable
data class Background(
    val type: BackgroundType = BackgroundType.AUTO,
    val color: Long = 0xFF1C1B1F,
    val method: BlurMethod = BlurMethod.SCALED,
    val radius: Int = 12,
)

@Serializable
data class Card(
    val id: Long,
    val name: String = "",
    /** Preview color when the card has no photo. ARGB. */
    val color: Long = DEFAULT_CARD_COLOR,
    val style: CardStyle = CardStyle.GRADIENT,
    /** Optional secondary color for card effects; null derives one automatically. */
    val accentColor: Long? = null,
    /** Effect intensity in 10..100 for non-solid styles. */
    val effectStrength: Int = DEFAULT_CARD_EFFECT_STRENGTH,
    val isFolder: Boolean = false,
    /** Parent folder id; null for root items and for folders themselves. */
    val folderId: Long? = null,
    val sortIndex: Int = 0,
    val createdAt: Long = 0L,
) {
    val appearance: CardAppearance
        get() = CardAppearance(color, style, accentColor, effectStrength.coerceIn(10, 100))
}

@Serializable
data class Code(
    val id: Long,
    val cardId: Long,
    val content: String,
    /** [loyalty.card.wallet.barcode.BarcodeFormat] name. */
    val format: String,
    /** Photo this code was scanned from; null for manually created codes. */
    val photoId: Long? = null,
    val sortIndex: Int = 0,
    val createdAt: Long = 0L,
)

@Serializable
data class Photo(
    val id: Long,
    val cardId: Long,
    /** Baked (background included) JPEG shown everywhere. */
    val file: String,
    /** Compressed original used by the editor; null when omitted or cleared. */
    val original: String? = null,
    val edit: PhotoEdit = PhotoEdit(),
    val sortIndex: Int = 0,
    val createdAt: Long = 0L,
)

@Serializable
data class WalletData(
    val schemaVersion: Int = SCHEMA_VERSION,
    val nextId: Long = 1,
    val cards: List<Card> = emptyList(),
    val codes: List<Code> = emptyList(),
    val photos: List<Photo> = emptyList(),
) {
    fun card(id: Long): Card? = cards.firstOrNull { it.id == id }

    /** Folders live in the root list; cards live in their folder's list. */
    fun itemsIn(folderId: Long?): List<Card> =
        cards.filter { if (it.isFolder) folderId == null else it.folderId == folderId }.sortedBy { it.sortIndex }

    fun cardsIn(folderId: Long?): List<Card> = cards.filter { !it.isFolder && it.folderId == folderId }.sortedBy { it.sortIndex }

    fun codesOf(cardId: Long): List<Code> = codes.filter { it.cardId == cardId }.sortedBy { it.sortIndex }

    fun photosOf(cardId: Long): List<Photo> = photos.filter { it.cardId == cardId }.sortedBy { it.sortIndex }

    /** First photo in display order; the cover survives deletions of earlier photos. */
    fun coverOf(cardId: Long): Photo? = photosOf(cardId).firstOrNull()

    fun photoFileNames(): Set<String> = photos.flatMap { listOfNotNull(it.file, it.original) }.toSet()

    /** Removes orphaned records so a damaged file can never break the whole wallet. */
    fun sanitized(): WalletData {
        val cardIds = cards.map { it.id }.toSet()
        val folderIds = cards.filter { it.isFolder }.map { it.id }.toSet()
        val photoIds = photos.map { it.id }.toSet()
        val validCards = cards.filter { it.isFolder || it.folderId == null || it.folderId in folderIds }
        val validCodes = codes.filter { it.cardId in cardIds && (it.photoId == null || it.photoId in photoIds) }
        val validPhotos =
            photos
                .filter { it.cardId in cardIds }
                .map { it.copy(original = it.original?.takeIf(String::isNotBlank)) }
        return copy(
            cards = validCards,
            codes = validCodes,
            photos = validPhotos,
            nextId =
                maxOf(
                    nextId,
                    validCards.maxOfOrNull { it.id + 1 } ?: 1L,
                    validPhotos.maxOfOrNull { it.id + 1 } ?: 1L,
                    validCodes.maxOfOrNull { it.id + 1 } ?: 1L,
                ),
        )
    }
}
