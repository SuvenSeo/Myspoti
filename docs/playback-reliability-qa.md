# Playback reliability checks

Run with the app's existing 16-bit and 24-bit FLAC tones, or media you own or have permission to use. Test the normal source preference and Strict FLAC independently.

1. In Settings → Playback, turn on Strict FLAC and restart. Test a declared FLAC stream, a non-FLAC stream and an unavailable stream. No missed or slow extension result should start Spotify. Test a mislabeled sample when Media3 reports its selected format. Turning off Strict FLAC restores normal fallback.
2. Build a queue with two occurrences of the same track, a download and a streamed entry. Add, move and remove rows without changing tracks. Close the app and restart. The local queue should come back in order, including duplicate occurrences and the manually queued section. Repeat with shuffle on; it should not draw a new order.
3. Interrupt a stream after it starts. Let it briefly play and fail again. Check that it cannot loop through retries, and pause or skip before a pending retry completes. Check that no stale retry resumes after that action.
4. Play a cold track with loudness normalization on. Push the analysis result late. The current play should keep the automatic gain it started with. Replay once analysis is cached; verify normalization is still available.
5. Check a short and extended rebuffer with the screen locked and via Bluetooth. Check the player, mini player and notification state. Smoke-test both Original and Full Bleed.
6. On a Spotify-only playback refusal, verify that retry does not enable shuffle or silently replay a different track. With source preference (not strict mode), also verify the playhead on an extension-to-Spotify fallback.

Device files and downloaded audio remain playable in strict mode. Strict FLAC controls extension music source selection, not Android's output format, Bluetooth encoding, or audio effects. Spotify itself owns the queue received from a remote Connect device.
