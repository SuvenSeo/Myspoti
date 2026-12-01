// A starter Myspoti extension (docs/extensions/API.md). One hook: `home` adds a section to the
// bottom of Home, drawn by the app itself from the blocks returned here.
//
//   myspoti-ext check .        the manifest, and that this script loads
//   myspoti-ext run . home     calls the hook as the app does and prints the blocks it answered
//
// Everything the app offers is on `myspoti` (API.md section 5): http, storage, settings, the
// player, the Spotify account, blocks, pages. Nothing else exists here: no fetch, no timers.

// The language the app shows ("fr", "pt-BR"), read where the text is built so it follows a
// change of language without a reload. An older app has no locale: fall back to English.
function greeting() {
  var lang = (myspoti.locale || 'en').split('-')[0];
  /** @type {Record<string, string>} */
  var hellos = { fr: 'Bonjour', de: 'Hallo', es: 'Hola', pt: 'Ola', it: 'Ciao', nl: 'Hallo' };
  return hellos[lang] || 'Hello';
}

myspoti.provide('home', function () {
  return {
    blocks: [
      {
        type: 'section',
        title: myspoti.extension.name,
        subtitle: greeting() + ' from a Myspoti extension',
        blocks: [
          // Replace this with something only your extension can show: a few lines of text, a
          // card opening a song, a list of tracks, a button that calls your `tap` hook.
          { type: 'text', text: 'Edit main.js and manifest.json, then publish this extension.', style: 'body' },
          {
            type: 'card',
            title: "Today's Top Hits",
            subtitle: 'A card the app opens itself',
            open: 'spotify:playlist:37i9dQZF1DXcBWIGoYBM5M'
          }
        ]
      }
    ]
  };
});
