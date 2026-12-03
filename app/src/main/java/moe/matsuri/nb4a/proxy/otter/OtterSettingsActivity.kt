package moe.matsuri.nb4a.proxy.otter

import android.content.ClipboardManager
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.preference.EditTextPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.ktx.Logs
import io.nekohasekai.sagernet.ui.profile.ProfileSettingsActivity

class OtterSettingsActivity : ProfileSettingsActivity<OtterBean>() {

    override fun createEntity() = OtterBean()

    override fun OtterBean.init() {
        DataStore.profileName = name
        DataStore.serverOtterLink = link
        DataStore.serverOtterDisableQuic = disableQuic
    }

    override fun OtterBean.serialize() {
        name = DataStore.profileName
        link = DataStore.serverOtterLink.trim()
        disableQuic = DataStore.serverOtterDisableQuic

        // keep the display fields in sync with the node link
        if (link.isNotBlank()) {
            runCatching {
                val parsed = parseOtter(link)
                serverAddress = parsed.serverAddress
                serverPort = parsed.serverPort
                serverName = parsed.serverName
                if (parsed.disableQuic) {
                    disableQuic = true
                }
                if (name.isBlank()) {
                    name = parsed.name
                }
            }.onFailure {
                Logs.w("invalid otter link", it)
            }
        }
    }

    override fun PreferenceFragmentCompat.createPreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        addPreferencesFromResource(R.xml.otter_preferences)

        findPreference<Preference>(KeyImportClipboard)?.setOnPreferenceClickListener {
            val clipboard = ContextCompat.getSystemService(
                requireContext(), ClipboardManager::class.java
            )
            val text = clipboard?.primaryClip
                ?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)
                ?.coerceToText(requireContext())
                ?.toString()

            if (text.isNullOrBlank()) {
                return@setOnPreferenceClickListener true
            }

            findPreference<EditTextPreference>(KeyLink)?.text = text.trim()
            true
        }
    }

    companion object {
        private const val KeyLink = "serverOtterLink"
        private const val KeyImportClipboard = "otterImportClipboard"
    }
}
