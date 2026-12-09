"""Host tests for the passive Sonnet device report; no Android device needed."""
import unittest
from sonnet11_smoke import app_pss_kb, display_state, session_state, summary


class SmokeTest(unittest.TestCase):
    def test_exact_package_and_active_session(self):
        dump = """
 x:
   package=app.myspoti.stable.dev
   active=true
   state=PlaybackState {state=3, position=5, buffered position=0, updated=7}
 y:
   package=app.myspoti.stable
   active=false
   state=PlaybackState {state=3, position=6, buffered position=0, updated=8}
 z:
   package=app.myspoti.stable
   active=true
   state=PlaybackState {state=6, position=100, buffered position=130, updated=9}
   metadata: size=2, description=Authorized fixture, , null
 """
        self.assertEqual(session_state(dump, "app.myspoti.stable"),
                         ("buffering", 100, 9, "Authorized fixture, , null"))
        self.assertEqual(session_state(dump, "not.installed"), ("missing", None, None, None))

    def test_ignore_position_not_positioned_and_other_app(self):
        dump = " package=app.myspoti.stable\n active=true\n state=PlaybackState {state=2, position=-1, updated=9}"
        self.assertEqual(session_state(dump, "app.myspoti.stable"), ("paused", -1, 9, None))
        self.assertEqual(display_state("Display Power: state=DOZE_SUSPEND\n"), "doze_suspend")
        self.assertEqual(display_state("screen on"), "unknown")

    def test_pss_fields(self):
        self.assertEqual(app_pss_kb("TOTAL PSS: 83,971    TOTAL RSS: 109,608"), 83971)
        self.assertEqual(app_pss_kb("  TOTAL  8341  3200"), 8341)
        self.assertIsNone(app_pss_kb("No process found."))

    def test_summary_does_not_infer_progress_from_cached_playing(self):
        p = [{"session": "playing", "display": "off", "advanced": False}] * 3
        self.assertEqual(summary(p, "playing", True)["result"], "review")
        p[2] = {**p[2], "advanced": True}
        self.assertEqual(summary(p, "playing", True)["result"], "pass")
        p[1] = {**p[1], "display": "unknown"}
        self.assertEqual(summary(p, "playing", True)["result"], "review")


if __name__ == "__main__":
    unittest.main()
