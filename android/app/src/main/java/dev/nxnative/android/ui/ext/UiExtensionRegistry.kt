package dev.nxnative.android.ui.ext

import androidx.compose.runtime.Composable
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Layer-3 developer customization slots.
 * Game-specific skin overlays (android/app/src/skins/<name>/java/) can register bespoke composables
 * at application startup without modifying core launcher or in-game panel code.
 */
data class GameSectionSlot(
    val id: String,
    val title: String,
    val targetTitleId: String? = null,
    val content: @Composable (titleId: String) -> Unit,
)

data class InGameTabSlot(
    val id: String,
    val label: String,
    val targetTitleId: String? = null,
    val content: @Composable (titleId: String) -> Unit,
)

data class SecondaryDeckSlot(
    val id: String,
    val targetTitleId: String? = null,
    val content: @Composable (titleId: String) -> Unit,
)

object UiExtensionRegistry {
    private val gameSections = CopyOnWriteArrayList<GameSectionSlot>()
    private val inGameTabs = CopyOnWriteArrayList<InGameTabSlot>()
    private val secondaryDecks = CopyOnWriteArrayList<SecondaryDeckSlot>()

    fun registerGameSection(slot: GameSectionSlot) {
        gameSections.removeAll { it.id == slot.id }
        gameSections.add(slot)
    }

    fun registerInGameTab(slot: InGameTabSlot) {
        inGameTabs.removeAll { it.id == slot.id }
        inGameTabs.add(slot)
    }

    fun registerSecondaryDeck(slot: SecondaryDeckSlot) {
        secondaryDecks.removeAll { it.id == slot.id }
        secondaryDecks.add(slot)
    }

    fun gameSectionsFor(titleId: String): List<GameSectionSlot> =
        gameSections.filter { it.targetTitleId == null || it.targetTitleId.equals(titleId, ignoreCase = true) }

    fun inGameTabsFor(titleId: String): List<InGameTabSlot> =
        inGameTabs.filter { it.targetTitleId == null || it.targetTitleId.equals(titleId, ignoreCase = true) }

    fun secondaryDeckFor(titleId: String): SecondaryDeckSlot? =
        secondaryDecks.firstOrNull { it.targetTitleId.equals(titleId, ignoreCase = true) }
            ?: secondaryDecks.firstOrNull { it.targetTitleId == null }
}
