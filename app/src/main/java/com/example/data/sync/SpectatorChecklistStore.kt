package com.example.data.sync

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.spectatorDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "spectator_playbook_prefs"
)

data class SpectatorChecklistStep(
    val id: String,
    val title: String,
    val subtitle: String,
    val tag: String
)

data class SpectatorPlaybookPhase(
    val phaseNumber: Int,
    val title: String,
    val badge: String,
    val summary: String,
    val steps: List<String>,
    val proTip: String
)

object SpectatorPlaybookCatalog {
    val checklistSteps = listOf(
        SpectatorChecklistStep(
            id = "step_spare_device_power",
            title = "Spare Phone Charged & Awake",
            subtitle = "Keep spare Android device plugged in, auto-sleep set to max, and Do Not Disturb enabled.",
            tag = "DEVICE"
        ),
        SpectatorChecklistStep(
            id = "step_secondary_account",
            title = "Secondary ScarFall Account Logged In",
            subtitle = "Sign into ScarFall with a dedicated spectator account (never your main player ID).",
            tag = "ACCOUNT"
        ),
        SpectatorChecklistStep(
            id = "step_spectator_seat",
            title = "Joined Room in Spectator Seat",
            subtitle = "Enter Room ID & Password on the spare phone and move to the Observer/Spectator slot before start.",
            tag = "SEAT"
        ),
        SpectatorChecklistStep(
            id = "step_lobby_sync",
            title = "Lobby Slots & Credentials Synced",
            subtitle = "Capture lobby screenshot (or run Webhook sync) so ScarDrop reflects verified Room ID & slot count.",
            tag = "OCR / API"
        ),
        SpectatorChecklistStep(
            id = "step_go_live",
            title = "Status Switched to LIVE on Drop",
            subtitle = "Mark tournament LIVE once the drop plane launches so late signups lock cleanly.",
            tag = "LIVE"
        ),
        SpectatorChecklistStep(
            id = "step_final_scoreboard",
            title = "Post-Match Scoreboard Synced & Completed",
            subtitle = "Screenshot final standings or pull Bot JSON to record kills/placements and mark COMPLETED.",
            tag = "PAYOUT"
        )
    )

    val phases = listOf(
        SpectatorPlaybookPhase(
            phaseNumber = 1,
            title = "Prepare Spare Android Device",
            badge = "PRE-LOBBY",
            summary = "Dedicate a second Android phone or tablet purely for observing so your match feed never drops.",
            steps = listOf(
                "Sign in to ScarFall on the spare device using a dedicated observer/bot account.",
                "Enable Do Not Disturb so incoming calls or banners never block lobby numbers during OCR.",
                "Connect to stable Wi-Fi or 5G and keep battery above 40% or plugged into power."
            ),
            proTip = "Turn off blue-light filters/night mode on the spare phone so screenshot text stays high-contrast for ML Kit OCR."
        ),
        SpectatorPlaybookPhase(
            phaseNumber = 2,
            title = "Enter Room & Claim Spectator Seat",
            badge = "OBSERVER",
            summary = "Keep player capacity 100% accurate by placing the bot account strictly in the Observer seat.",
            steps = listOf(
                "Open the room in ScarDrop (Host or Verified Moderator access) and copy the Room ID & Password.",
                "In ScarFall on the spare phone, tap Custom Room -> Enter Room ID & Password.",
                "Immediately move your spare account from a player team slot into the Spectator / Observer slot."
            ),
            proTip = "Never leave the spectator account in a combat slot when starting—otherwise a registered squad gets blocked."
        ),
        SpectatorPlaybookPhase(
            phaseNumber = 3,
            title = "Sync Pre-Match Lobby via OCR or Webhook",
            badge = "OCR + API",
            summary = "Push accurate credentials and live joined slots from the spare device into ScarDrop before launch.",
            steps = listOf(
                "OCR Path: Take a clear screenshot of the ScarFall custom lobby showing Room ID, Password, and X/Max slots, then tap Scan Screenshot in ScarDrop.",
                "Webhook Path: If running an external companion webhook server, tap Pull Bot API (or Paste Bot JSON) to pull live telemetry directly.",
                "Review the parsed Room ID, Password, and Filled Slots, set status to LIVE on launch, and tap Apply Live Sync."
            ),
            proTip = "No extra storage permission is required—ScarDrop uses Android Photo Picker to read only the screenshot you select."
        ),
        SpectatorPlaybookPhase(
            phaseNumber = 4,
            title = "Spectate Match & Record Final Scoreboard",
            badge = "RESULTS",
            summary = "Stay in spectator camera until final standings render so players receive verified ScarCoin payouts.",
            steps = listOf(
                "Keep the spare device spectating until the Victory / Final Standings table appears on screen.",
                "Capture the scoreboard screenshot (or emit final 'entries' JSON via your Bot Webhook) showing rank, player IGN, and kills.",
                "Run Scan Screenshot or Pull Bot API in ScarDrop—matched IGNs auto-fill kills/placements; mark status COMPLETED so winners can claim ScarCoins."
            ),
            proTip = "Remind players to keep their ScarFall IGN in Operator HUD identical to their in-game name so auto-matching hits 100%."
        )
    )
}

class SpectatorChecklistStore(private val context: Context) {
    private val completedKey = stringSetPreferencesKey("completed_spectator_steps")

    val completedStepIds: Flow<Set<String>> = context.spectatorDataStore.data.map { prefs ->
        prefs[completedKey] ?: emptySet()
    }

    suspend fun toggleStep(stepId: String) {
        context.spectatorDataStore.edit { prefs ->
            val current = prefs[completedKey] ?: emptySet()
            prefs[completedKey] = if (stepId in current) current - stepId else current + stepId
        }
    }

    suspend fun resetAll() {
        context.spectatorDataStore.edit { prefs ->
            prefs[completedKey] = emptySet()
        }
    }
}
