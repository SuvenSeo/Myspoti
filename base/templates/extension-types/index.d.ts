// Types for the Myspoti extension API, version 1.
//
// Declared from the app's own sources rather than from the prose: the actions of
// `extensions/Actions.kt`, the hooks and the shapes they answer (`Hooks.kt`, `Blocks.kt`,
// `Romanize.kt`, `Outcome.kt`), `manifest.json` (`Manifest.kt`), and the `myspoti` object the
// sandbox builds (`ExtensionRuntime.kt`, `prelude.js`). Where a name here differs from the app,
// the app is right: send a report.
//
// An extension script is not a module. Add this file to your project and the editor gives you
// `myspoti` and every action, hook and block the app knows:
//
//   { "compilerOptions": { "allowJs": true, "checkJs": true },
//     "include": ["main.js", "extension-types/index.d.ts"] }
//
// Types describe what the app accepts; they do not grant anything. What an extension may do is
// its manifest's `actions`, checked by the app and shown to the user before installing.

declare const myspoti: Myspoti.Api;

declare namespace Myspoti {
    // ── The manifest (manifest.json, API.md section 2) ──

    /** Every action of the closed catalogue, as a manifest names it in `actions[].name`. */
    type ActionName =
        | 'playback.control'
        | 'playback.queue'
        | 'playback.mirror'
        | 'playback.events'
        | 'lyrics.provide'
        | 'lyrics.romanize'
        | 'trackinfo.provide'
        | 'audio.source'
        | 'download.source'
        | 'home.sections'
        | 'search.provide'
        | 'menu.items'
        | 'player.buttons'
        | 'settings.page'
        | 'notify'
        | 'library.read'
        | 'library.write'
        | 'playlists.write'
        | 'spotify.catalog'
        | 'spotify.raw'
        | 'network'
        | 'webview.page'
        | 'webview.auth'
        | 'storage'
        | 'ui.style'
        | 'attest';

    /** Where the store files an extension. A category its actions do not fit is filed under 'other'. */
    type Category = 'lyrics' | 'playback' | 'library' | 'discovery' | 'stats' | 'look' | 'social' | 'tools' | 'other';

    /** One entry of `actions`: an action and the reason the user reads next to its icon (1 to 80 characters). */
    interface ManifestAction {
        name: ActionName;
        why: string;
        /** `network` only, at least one: `api.example.com`, `*.example.com`, or `*` (any host, critical). */
        hosts?: string[];
        /** `spotify.raw` only: the writes it needs, `"POST https://host/path"`, 8 at most. */
        writes?: string[];
    }

    interface ManifestSetting {
        key: string;
        type?: 'text' | 'secret' | 'toggle' | 'number' | 'choice' | 'button';
        label: string;
        description?: string;
        default?: unknown;
        /** `choice` only. */
        options?: string[];
        /** Also shown in Settings → Playback or Downloads, while this extension leads there. */
        section?: 'playback' | 'downloads';
        /** `quality` on a choice: the extension's quality, in the place of the app's own. */
        role?: 'quality';
        /** One value on Wi-Fi and one on mobile data. */
        perNetwork?: boolean;
    }

    interface Manifest {
        id: string;
        name: string;
        version: string;
        versionCode?: number;
        apiVersion?: number;
        author: string;
        description?: string;
        homepage?: string;
        main?: string;
        actions: ManifestAction[];
        /** The hosts audio, download and block image addresses may name, besides `network`'s. */
        media?: { hosts: string[] };
        settings?: ManifestSetting[];
        icon?: string;
        category?: Category;
        tags?: string[];
        minAppVersion?: string;
        changelog?: string;
        welcome?: { message: string; steps?: string[] };
        replaces?: string[];
        conflictsWith?: string[];
        /** Read by an app with `ui.style`; see UI-LOOKS.md. */
        ui?: Record<string, unknown>;
        translations?: Record<string, unknown>;
        /** https pictures of the extension at work, 5 at most: shown on its store page before download. */
        screenshots?: string[];
        /** Old format (before actions). Still installed, mapped to actions. */
        provides?: string[];
        permissions?: { name: string; hosts?: string[]; why?: string }[];
    }

    // ── What a hook is given ──

    /** A song, as every hook and event receives it. */
    interface Track {
        /** Spotify's id; empty for a local file. */
        id: string;
        uri: string;
        title: string;
        /** The first artist. */
        artist: string;
        artists: string[];
        album: string;
        durationMs: number;
        isrc?: string;
        cover?: string;
    }

    type LyricsInput = Track;
    type TrackInfoInput = Track;
    type PlayerInput = Track;

    interface AudioInput extends Track {
        /** True when the app asks before the song plays: the answer is kept and played as given. */
        ahead: boolean;
    }

    interface DownloadInput extends Track {
        quality: DownloadQuality;
    }

    /** `hi-res` is the best there is, `cd` 16-bit lossless, `small` a small lossy file. */
    type DownloadQuality = 'hi-res' | 'cd' | 'small';

    interface RomanizeInput {
        track: Track;
        /** As the lyrics' source gives it. */
        language?: string;
        /** The lines left without a romanization, by their index in the song. */
        lines: { index: number; text: string }[];
    }

    /** `home` is asked with nothing; `page` and `status` too. */
    type NoInput = Record<string, never>;

    interface SearchInput {
        query: string;
    }

    type MenuKind = 'track' | 'album' | 'playlist' | 'artist';

    interface MenuInput {
        kind: MenuKind;
        uri: string;
        title: string;
        subtitle?: string;
    }

    interface TapInput {
        /** The `action` of the block that was tapped. */
        action: string;
        /** Where it was: 'home', 'search', 'player', 'trackinfo', 'menu.track'… */
        surface: string;
        /** What the place is about, as JSON: empty on Home and in search. */
        context: Record<string, unknown>;
    }

    /** What a page posts goes to the `message` hook as it was sent. */
    type MessageInput = unknown;

    // ── What a hook answers ──

    interface LyricWord {
        /** ms */
        time: number;
        end?: number;
        text: string;
    }

    interface LyricLine {
        /** ms; absent for plain lyrics. */
        time?: number;
        end?: number;
        text: string;
        words?: LyricWord[];
        translation?: string;
        romanization?: string;
        /** Who sings it: 1, 2, or 0 for together. */
        voice?: number;
        background?: string;
    }

    /** `lyrics`: `lines` for timed lyrics, or `plain` for text. 3000 lines at most. */
    interface LyricsAnswer {
        provider?: string;
        synced?: boolean;
        translationLanguage?: string;
        lines: LyricLine[];
    }

    interface PlainLyricsAnswer {
        provider?: string;
        plain: string;
    }

    interface RomanizeAnswer {
        lines: { index: number; romanization: string }[];
    }

    interface AudioAnswer {
        /** Where the audio is: an https address on a host the manifest declares. */
        url?: string;
        /** Instead of `url`: a base64 MPEG-DASH manifest of FLAC in fragmented MP4. */
        manifest?: string;
        headers?: Record<string, string>;
        mimeType?: string;
        durationMs?: number;
        /** How long the answer stays good, ms: the app asks again after it. */
        expiresInMs?: number;
        bitDepth?: number;
        sampleRate?: number;
        codec?: string;
        /** Shown in the player when the fields above say nothing, 80 characters at most. */
        source?: string;
        transform?: FileTransform;
    }

    type DownloadFormat = 'flac' | 'dash-flac' | 'm4a' | 'mp3';

    interface DownloadFile {
        url?: string;
        /** `dash-flac` only: a base64 MPEG-DASH manifest. */
        manifest?: string;
        headers?: Record<string, string>;
        format: DownloadFormat;
        bitDepth?: number;
        sampleRate?: number;
        sizeHint?: number;
        provider?: string;
        /** The file is the song's exact recording, found by its ISRC. */
        isrcMatched?: boolean;
        transform?: FileTransform;
    }

    /** Encrypted bytes the app decrypts as it reads them (SOURCE-PIPELINES.md). */
    interface FileTransform {
        algorithm: 'blowfish-cbc-pattern';
        keyHex: string;
        ivHex: string;
        segmentBytes?: number;
        every?: number;
        offset?: number;
    }

    /** Why a source hook has nothing (feature `results`), instead of answering null. */
    interface OutcomeAnswer {
        outcome: 'found' | 'not-found' | 'sign-in' | 'rate-limited' | 'quality-unavailable' | 'server-down' | 'network' | 'skipped' | 'bug';
        retryAfterMs?: number;
        untilMs?: number;
        detail?: string;
        /** `quality-unavailable`: the qualities it has. */
        available?: string[];
    }

    // ── Blocks: what the app draws from `trackinfo`, `home`, `search`, `menu`, `player` ──

    /** The icons a block may name; anything else is drawn as 'extension'. */
    type BlockIcon =
        | 'add' | 'album' | 'artist' | 'bolt' | 'bookmark' | 'chart' | 'check' | 'download' | 'edit' | 'extension'
        | 'favorite' | 'headphones' | 'info' | 'language' | 'link' | 'lyrics' | 'mic' | 'music' | 'open' | 'play'
        | 'playlist' | 'queue' | 'radio' | 'refresh' | 'repeat' | 'search' | 'settings' | 'share' | 'shuffle'
        | 'star' | 'timer' | 'translate' | 'tune' | 'volume';

    type SpotifyUri = `spotify:${'track' | 'album' | 'playlist' | 'artist' | 'show' | 'episode'}:${string}`;

    interface BlockBase {
        /** A Spotify page the app opens, or the `action` of a block that calls your `tap` hook. One of the two. */
        open?: SpotifyUri;
        action?: string;
    }

    interface SectionBlock {
        type: 'section';
        title?: string;
        subtitle?: string;
        blocks: Block[];
    }

    interface CardBlock extends BlockBase {
        type: 'card';
        title: string;
        subtitle?: string;
        image?: string;
    }

    interface ItemEntry {
        uri: SpotifyUri;
        title: string;
        subtitle?: string;
        image?: string;
    }

    interface ItemsBlock {
        type: 'tracks' | 'albums' | 'playlists' | 'artists';
        title?: string;
        items: ItemEntry[];
    }

    interface ButtonBlock extends BlockBase {
        type: 'button';
        label: string;
        icon?: BlockIcon;
        action: string;
    }

    interface MenuBlock extends BlockBase {
        type: 'menu';
        label: string;
        icon?: BlockIcon;
        action: string;
    }

    interface TextBlock {
        type: 'text';
        text: string;
        style?: 'title' | 'body' | 'caption';
    }

    interface ImageBlock extends BlockBase {
        type: 'image';
        url: string;
        /** width / height, 0.5 to 3; 1.78 when absent. */
        ratio?: number;
    }

    type Block = SectionBlock | CardBlock | ItemsBlock | ButtonBlock | MenuBlock | TextBlock | ImageBlock;

    /** A blocks hook answers a list (or one block, or `{ blocks }`); null when it has nothing. */
    type BlocksAnswer = Block[] | Block | { blocks: Block[] };

    interface PageAnswer {
        html: string;
        title?: string;
    }

    interface StatusAnswer {
        /** False: the app skips this extension's audio and downloads for a while. */
        live: boolean;
        detail?: string;
    }

    // ── Events (`myspoti.on`) ──

    /** `track`: the song, and where its audio comes from. */
    interface TrackEvent extends Track {
        origin: PlaybackOrigin;
        providerId: string | null;
    }

    type PlaybackOrigin = 'spotify' | 'download' | 'audio-source' | 'local-file';

    /** `playback`: what happened to the song, in Myspoti's player or the Spotify Web Player. */
    interface PlaybackEvent {
        type: 'start' | 'progress' | 'pause' | 'resume' | 'seek' | 'skip' | 'end';
        track: Track;
        positionMs: number;
        durationMs: number;
        /** ms since 1970. */
        timestamp: number;
        /** `local` (downloads, local files, extensions' audio) or `spotify`. */
        source: 'local' | 'spotify';
        contextUri: string;
        shuffle: boolean;
        /** play / next / skip / forward / backward / other / finished / stop; null for progress, pause, resume. */
        reason: string | null;
        playedMs: number;
        origin: PlaybackOrigin;
        providerId: string | null;
    }

    interface AuthResult {
        id: string;
        /** The callback address the sign-in page reached, its query holding the answer. */
        url?: string;
        error?: string;
    }

    /** `setting`: one of your settings changed, was pressed (a button), or changed with the network. */
    interface SettingEvent {
        key: string;
        pressed?: boolean;
        network?: boolean;
    }

    // ── `myspoti` ──

    type HttpMethod = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE' | 'HEAD';

    interface HttpRequest {
        url: string;
        method?: HttpMethod;
        headers?: Record<string, string>;
        /** Text, or anything else to send as JSON. */
        body?: unknown;
        /** ms, default 15000, kept between 1000 and 20000 and cut to what is left of the call. */
        timeout?: number;
    }

    interface HttpResponse {
        status: number;
        /** Lower case names; several values joined by ", ". */
        headers: Record<string, string>;
        body: string;
        /** True for 2xx. A 4xx or 5xx does not throw. */
        ok: boolean;
        json<T = any>(): T;
    }

    /** `http.all`: up to 4 requests sent together, the answers in the same order. */
    type HttpAllAnswer = HttpResponse | { error: string };

    interface Storage {
        get<T = any>(key: string): T | undefined;
        /** Any JSON value. 512 KB in all, then it throws. */
        set(key: string, value: unknown): void;
        remove(key: string): void;
    }

    interface Settings {
        /** The user's value, else the manifest's default, else undefined. */
        get<T = any>(key: string): T | undefined;
    }

    interface Player {
        /** The song playing in Myspoti, or null. */
        current(): Track | null;
        play(): boolean;
        pause(): boolean;
        next(): boolean;
        previous(): boolean;
        seek(ms: number): boolean;
    }

    /** The areas of the signed-in Spotify account. Each method's arguments are positional. */
    type SpotifyArea = 'player' | 'search' | 'catalog' | 'library' | 'playlists' | 'home' | 'podcasts' | 'users' | 'extras' | 'devices' | 'recents' | 'blends' | 'raw';

    /** `myspoti.spotify.<area>.<method>(...args)`: the method's result, or null. Only the methods of API.md section 6 exist. */
    type SpotifyApi = { [area in SpotifyArea]: Record<string, (...args: any[]) => any> };

    interface Auth {
        /** Opens a sign-in page of its own and returns its id at once; `on('auth')` gets the answer later. */
        open(request: { url: string; callback: string; hidden?: boolean }): string;
    }

    interface Attest {
        enroll(challenge: string): { publicKey: string; certChain: string[] };
        publicKey(): string | null;
        sign(text: string): string;
        reset(): void;
    }

    interface Util {
        /** Synchronous backoff on the extension's thread, at most 2000 ms, counted in the call's time. */
        sleep(ms: number): void;
        base64Encode(text: string): string;
        base64Decode(text: string): string;
        md5(text: string): string;
        sha1(text: string): string;
        sha256(text: string): string;
        hmacSha256(key: string, text: string): string;
    }

    interface Api {
        apiVersion: 1;
        /** The language the app shows, as a BCP 47 tag; read it where you build text. */
        readonly locale: string;
        extension: { id: string; name: string; version: string; mirror?: true; attest?: true };
        /** What this app understands beyond the first API: 'http.all', 'status', 'results', 'audio.ahead', 'util.sleep'… */
        readonly features: readonly string[];

        // One overload per hook: the input it is given and what it may answer.
        provide(hook: 'lyrics', fn: (input: LyricsInput) => LyricsAnswer | PlainLyricsAnswer | OutcomeAnswer | null): void;
        provide(hook: 'lyrics-romanize', fn: (input: RomanizeInput) => RomanizeAnswer | null): void;
        provide(hook: 'audio-source', fn: (input: AudioInput) => AudioAnswer | OutcomeAnswer | null): void;
        provide(hook: 'download-source', fn: (input: DownloadInput) => DownloadFile[] | { files: DownloadFile[] } | DownloadFile | OutcomeAnswer | null): void;
        provide(hook: 'trackinfo', fn: (input: TrackInfoInput) => BlocksAnswer | null): void;
        provide(hook: 'home', fn: (input: NoInput) => BlocksAnswer | null): void;
        provide(hook: 'search', fn: (input: SearchInput) => BlocksAnswer | null): void;
        provide(hook: 'menu', fn: (input: MenuInput) => MenuBlock[] | { blocks: MenuBlock[] } | null): void;
        provide(hook: 'player', fn: (input: PlayerInput) => ButtonBlock[] | { blocks: ButtonBlock[] } | null): void;
        provide(hook: 'page', fn: (input: NoInput) => PageAnswer): void;
        provide(hook: 'message', fn: (input: MessageInput) => unknown): void;
        provide(hook: 'tap', fn: (input: TapInput) => void): void;
        provide(hook: 'status', fn: (input: NoInput) => StatusAnswer): void;

        on(event: 'track', fn: (input: TrackEvent) => void): void;
        on(event: 'playback', fn: (input: PlaybackEvent) => void): void;
        on(event: 'auth', fn: (input: AuthResult) => void): void;
        on(event: 'online', fn: (input: NoInput) => void): void;
        on(event: 'setting', fn: (input: SettingEvent) => void): void;

        http: {
            request(request: HttpRequest): HttpResponse;
            get(url: string, options?: { headers?: Record<string, string>; timeout?: number }): HttpResponse;
            post(url: string, body?: unknown, options?: { headers?: Record<string, string>; timeout?: number }): HttpResponse;
            /** Up to 4 at once (feature 'http.all'); a failed one answers `{ error }`. */
            all(requests: HttpRequest[]): HttpAllAnswer[];
        };

        /** "a=1&b=two" from { a: 1, b: 'two' }: null and undefined are left out. */
        query(params: Record<string, string | number | boolean | null | undefined>): string;

        storage: Storage;
        settings: Settings;
        player: Player;
        spotify: SpotifyApi;
        sources: { race(hook: 'audio-source' | 'download-source', query: Record<string, unknown>, lanes: string[]): AudioAnswer | DownloadFile[] | null };

        /** A short message on screen, 200 characters, with the extension's name. */
        notify(text: string): void;

        auth: Auth;
        attest: Attest;
        work: { whenOnline(): void };
        /** Asks the app to ask again for the blocks of 'home', 'search', 'menu', 'player' or 'trackinfo'. */
        ui: { refresh(place: 'home' | 'search' | 'menu' | 'player' | 'trackinfo'): void };
        /** Sends data to its own open page. */
        page: { post(data: unknown): void };
        util: Util;

        log(...args: unknown[]): void;
    }
}
