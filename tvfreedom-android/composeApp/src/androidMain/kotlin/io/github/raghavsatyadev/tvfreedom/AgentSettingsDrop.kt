package io.github.raghavsatyadev.tvfreedom

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.util.Log
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Lets an AI agent read and set every setting over adb, with no extra permission or exported
 * component: only the app itself and adb can write to its external files folder.
 * - `settings-import.json`, pushed in by the agent, is applied whenever an activity resumes, then
 *   renamed to `settings-import.applied.json`.
 * - `settings-import.result.json` says what was applied, ignored or rejected.
 * - `settings.current.json` holds every setting, rewritten on resume and when the app leaves the
 *   screen.
 *
 * See `docs/agent-settings.md` for the adb recipe.
 */
class AgentSettingsDrop(
  private val context: Context,
  private val scope: CoroutineScope,
  private val exportJson: suspend () -> String,
  /** Applies a settings document and returns the result document. */
  private val importJson: suspend (String) -> String,
) : Application.ActivityLifecycleCallbacks {

  private val mutex = Mutex()

  override fun onActivityResumed(activity: Activity) {
    scope.launch(Dispatchers.IO) {
      mutex.withLock {
        importIfDropped()
        writeCurrent()
      }
    }
  }

  override fun onActivityStopped(activity: Activity) {
    scope.launch(Dispatchers.IO) { mutex.withLock { writeCurrent() } }
  }

  private suspend fun importIfDropped() {
    val dir = context.getExternalFilesDir(null) ?: return
    val drop = File(dir, IMPORT_FILE)
    if (!drop.isFile) return
    val result =
      try {
        importJson(drop.readText())
      } catch (e: Exception) {
        Log.w(TAG, "Settings import failed", e)
        """{"ok": false, "applied": [], "ignored": [], "errors": ["Import failed: ${e.message}"]}"""
      }
    File(dir, RESULT_FILE).writeText(result)
    val done = File(dir, APPLIED_FILE)
    done.delete()
    if (!drop.renameTo(done)) drop.delete()
    Log.i(TAG, "Applied settings import: $result")
  }

  private suspend fun writeCurrent() {
    val dir = context.getExternalFilesDir(null) ?: return
    try {
      File(dir, CURRENT_FILE).writeText(exportJson())
    } catch (e: Exception) {
      Log.w(TAG, "Could not write $CURRENT_FILE", e)
    }
  }

  override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}

  override fun onActivityStarted(activity: Activity) {}

  override fun onActivityPaused(activity: Activity) {}

  override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

  override fun onActivityDestroyed(activity: Activity) {}

  private companion object {
    const val TAG = "AgentSettings"
    const val IMPORT_FILE = "settings-import.json"
    const val APPLIED_FILE = "settings-import.applied.json"
    const val RESULT_FILE = "settings-import.result.json"
    const val CURRENT_FILE = "settings.current.json"
  }
}
