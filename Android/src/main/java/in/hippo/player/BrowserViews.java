package in.hippo.player;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import java.util.*;
import static android.view.Gravity.*;
import static android.view.View.*;

/**
 * Fast, dirty-checked Home, dedicated Search, and Album Detail screens for Hippo.
 * Avoids redundant view rebuilds, caches albums & search state, and paginates large libraries.
 */
final class BrowserViews {
    private static final int HOME_PAGE_SIZE = 24;
    private static final int SEARCH_SONG_PAGE = 30;
    private static final int SEARCH_ALBUM_PAGE = 20;

    static final class AlbumGroup {
        final String key, title, artist, year, image, browseId;
        final boolean online;
        final ArrayList<Integer> localIndices = new ArrayList<>();
        final ArrayList<OnlineMusic.Song> onlineTracks = new ArrayList<>();

        AlbumGroup(String key, String title, String artist, String year, String image, String browseId, boolean online) {
            this.key = key;
            this.title = title;
            this.artist = artist;
            this.year = year;
            this.image = image;
            this.browseId = browseId;
            this.online = online;
        }

        int count() {
            return online ? onlineTracks.size() : localIndices.size();
        }
    }

    private final Main m;
    final FrameLayout homePanel, searchPanel, albumPanel;

    // Album cache
    private int cachedAlbumsVersion = -1;
    private final ArrayList<AlbumGroup> cachedAllAlbums = new ArrayList<>();

    // Home views & dirty tracking
    private ImageView homeHeroArt;
    private TextView homeHeroBadge, homeHeroTitle, homeHeroMeta, homeHeroAction;
    private TextView homeSongsCount;
    private final TextView[] homeFilters = new TextView[4];
    private int homeFilter = 0; // 0 All, 1 Audio, 2 Video, 3 Liked
    private int homeSongLimit = HOME_PAGE_SIZE;
    private LinearLayout recentRow, homeAlbumsRow, homeSongsList;
    private int renderedHomeVersion = -1, renderedHomeSelected = -1, renderedHomeFilter = -1, renderedHomeLimit = -1;
    private boolean renderedHeroPlaying = false;
    private int renderedHeroSelected = -1;

    // Mini player views & cache
    private final ImageView[] miniArts = new ImageView[3];
    private final TextView[] miniTitles = new TextView[3];
    private final TextView[] miniArtists = new TextView[3];
    private final Main.Icon[] miniPlays = new Main.Icon[3];
    private final int[] lastMiniIdx = {-1, -1, -1};
    private final String[] lastMiniIcon = {"", "", ""};

    // Search views & dirty tracking
    EditText searchInput;
    private Main.Icon searchClear;
    private final TextView[] searchTabs = new TextView[4]; // Music subfilters: All, Songs, Albums, Liked
    private final TextView[] mediaFilters = new TextView[2]; // Music, Video
    private LinearLayout musicTabsRow;
    private int mediaMode; // 0 Music, 1 Video
    private int searchTab = 0;
    private int searchSongLimit = SEARCH_SONG_PAGE;
    private int searchAlbumLimit = SEARCH_ALBUM_PAGE;
    private TextView searchStatus;
    private LinearLayout searchResults;
    private String lastOnlineQuery = "";
    private String lastVideoQuery = "";
    private String renderedSearchKey = "";
    private boolean searchingOnline = false;
    private boolean lastOnlineFailed = false;
    private final ArrayList<OnlineMusic.Song> onlineSongs = new ArrayList<>();
    private final ArrayList<OnlineMusic.Album> onlineAlbums = new ArrayList<>();
    private final ArrayList<YouTubeVideos.Video> onlineVideos = new ArrayList<>();
    private final Runnable onlineSearchTask;
    private final Runnable videoSearchTask;
    private final Runnable localSearchTask;

    // Album detail views & dirty tracking
    private ImageView albumCover;
    private TextView albumTitle, albumArtist, albumMeta;
    private LinearLayout albumTracksBox;
    private AlbumGroup currentAlbum;
    private boolean albumLoading;
    private String renderedAlbumKey = "";
    private int renderedAlbumVersion = -1, renderedAlbumSelected = -1;
    private boolean renderedAlbumPlaying = false, renderedAlbumLoading = false;
    private int renderedAlbumCount = -1;

    BrowserViews(Main owner, FrameLayout root) {
        this.m = owner;
        this.onlineSearchTask = this::runOnlineSearch;
        this.videoSearchTask = this::runVideoSearch;
        this.localSearchTask = this::refreshSearch;
        homePanel = buildHome(root);
        searchPanel = buildSearch(root);
        albumPanel = buildAlbum(root);
        searchPanel.setVisibility(GONE);
        albumPanel.setVisibility(GONE);
    }

    void cleanup() {
        m.handler.removeCallbacks(onlineSearchTask);
        m.handler.removeCallbacks(videoSearchTask);
        m.handler.removeCallbacks(localSearchTask);
    }

    private static String albumName(MediaItem item) {
        CharSequence raw = item.mediaMetadata.albumTitle;
        String value = raw == null ? "" : raw.toString().trim();
        if (!value.isEmpty()) return value;
        return item.mediaMetadata.mediaType == MediaMetadata.MEDIA_TYPE_VIDEO ? "Videos" : "Single";
    }

    private static String artistName(MediaItem item) {
        CharSequence raw = item.mediaMetadata.artist;
        return raw == null || raw.toString().trim().isEmpty() ? "Unknown Artist" : raw.toString().trim();
    }

    private static String titleName(MediaItem item) {
        CharSequence raw = item.mediaMetadata.title;
        return raw == null || raw.toString().trim().isEmpty() ? "Untitled" : raw.toString().trim();
    }

    private static String countLabel(int n) {
        return n == 1 ? "1 song" : n + " songs";
    }

    private MediaItem remoteArtItem(String key, String image) {
        return new MediaItem.Builder()
            .setMediaId("albumart://" + key)
            .setUri("albumart://" + key)
            .setMediaMetadata(new MediaMetadata.Builder()
                .setArtworkUri(image == null || image.isEmpty() ? null : Uri.parse(image))
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC).build())
            .build();
    }

    private void bindAlbumArt(ImageView view, AlbumGroup album) {
        if (!album.online && !album.localIndices.isEmpty()) {
            m.bindArt(view, album.localIndices.get(0));
        } else {
            m.bindArt(view, remoteArtItem(album.key, album.image == null ? "" : album.image));
        }
    }

    private ArrayList<AlbumGroup> allLocalAlbums() {
        if (cachedAlbumsVersion == m.dataVersion && !cachedAllAlbums.isEmpty()) {
            return cachedAllAlbums;
        }
        cachedAllAlbums.clear();
        LinkedHashMap<String, AlbumGroup> map = new LinkedHashMap<>();
        for (int i = 0; i < m.songs.size(); i++) {
            MediaItem item = m.songs.get(i);
            String title = albumName(item);
            String key = title.toLowerCase(Locale.ROOT);
            AlbumGroup group = map.get(key);
            if (group == null) {
                group = new AlbumGroup("local:" + key, title, artistName(item), "", "", "", false);
                map.put(key, group);
            }
            group.localIndices.add(i);
        }
        cachedAllAlbums.addAll(map.values());
        cachedAlbumsVersion = m.dataVersion;
        return cachedAllAlbums;
    }

    ArrayList<AlbumGroup> localAlbums(String query) {
        ArrayList<AlbumGroup> all = allLocalAlbums();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return all;
        ArrayList<AlbumGroup> out = new ArrayList<>();
        for (AlbumGroup g : all) {
            if (g.title.toLowerCase(Locale.ROOT).contains(q)
                || g.artist.toLowerCase(Locale.ROOT).contains(q)) {
                out.add(g);
            } else {
                for (int idx : g.localIndices) {
                    if (titleName(m.songs.get(idx)).toLowerCase(Locale.ROOT).contains(q)) {
                        out.add(g);
                        break;
                    }
                }
            }
        }
        return out;
    }

    private GradientDrawable cardBg(boolean active, int radiusDp) {
        GradientDrawable bg = m.pill(active ? 0xff22251d : m.PANEL, radiusDp);
        bg.setStroke(m.dp(1), active ? m.ORANGE : 0xff23232a);
        return bg;
    }

    // ------------------------------------------------------------------------
    // Mini Player + Bottom Nav shared helpers
    // ------------------------------------------------------------------------
    private LinearLayout buildMiniPlayer(LinearLayout parent, int slot) {
        LinearLayout mini = m.add(parent, m.line(false), m.F, 62, 0);
        GradientDrawable bg = m.pill(m.PANEL, 16);
        bg.setStroke(m.dp(1), 0xff28282f);
        mini.setBackground(bg);
        mini.setPadding(m.dp(9), m.dp(6), m.dp(8), m.dp(6));
        ((LinearLayout.LayoutParams) mini.getLayoutParams()).topMargin = m.dp(6);

        ImageView art = m.add(mini, m.art(10), 46, 46, 0);
        m.gap(mini, 10);
        LinearLayout info = m.add(mini, m.line(true), 0, m.F, 1);
        TextView title = m.add(info, m.label("", 14, m.WHITE), m.F, 22, 0);
        title.setTypeface(m.bold);
        TextView artist = m.add(info, m.label("", 11, m.MUTED), m.F, 16, 0);
        Main.Icon playBtn = m.add(mini, m.icon("Play", 20, m.ORANGE, m::toggle), 42, 44, 0);

        View.OnClickListener open = v -> m.showPlayerScreen();
        mini.setOnClickListener(open);
        art.setOnClickListener(open);
        info.setOnClickListener(open);

        miniArts[slot] = art;
        miniTitles[slot] = title;
        miniArtists[slot] = artist;
        miniPlays[slot] = playBtn;
        return mini;
    }

    private void addBottomNav(LinearLayout parent, int activeTab) {
        LinearLayout nav = m.add(parent, m.line(false), m.F, 52, 0);
        nav.setBackgroundColor(m.BG);
        addNavItem(nav, "Home", "Home", activeTab == 0, () -> m.showHomeScreen());
        addNavItem(nav, "Search", "Search", activeTab == 1, () -> m.openSearchPage("", 0));
        addNavItem(nav, "Albums", "Album", activeTab == 2, () -> m.openSearchPage("", 2));
        addNavItem(nav, "Mixer", "Equalizer", false, m::showMixer);
    }

    private void addNavItem(LinearLayout nav, String text, String iconName, boolean active, Runnable action) {
        LinearLayout item = m.add(nav, m.line(true), 0, m.F, 1);
        item.setGravity(CENTER);
        item.setClickable(true);
        int color = active ? m.ORANGE : m.MUTED;
        Main.Icon ic = m.add(item, m.icon(iconName, 20, color, null), 26, 26, 0);
        ic.setClickable(false);
        TextView lbl = m.add(item, m.label(text, 10, color), m.F, 16, 0);
        lbl.setGravity(CENTER);
        lbl.setTypeface(m.bold);
        item.setOnClickListener(v -> action.run());
    }

    private TextView sectionHeader(LinearLayout parent, String titleText, String actionText, Runnable action) {
        LinearLayout row = m.add(parent, m.line(false), m.F, 34, 0);
        TextView t = m.add(row, m.label(titleText, 18, m.WHITE), 0, m.F, 1);
        t.setTypeface(m.bold);
        if (actionText != null) {
            TextView act = m.add(row, m.label(actionText, 13, action != null ? m.ORANGE : m.MUTED), m.W, m.F, 0);
            act.setTypeface(m.bold);
            if (action != null) act.setOnClickListener(v -> action.run());
            return act;
        }
        return null;
    }

    private TextView makeShowMoreButton(String text, Runnable action) {
        TextView btn = m.chip(text, action);
        btn.setTextColor(m.ORANGE);
        GradientDrawable bg = m.pill(m.PANEL, 16);
        bg.setStroke(m.dp(1), 0xff30303a);
        btn.setBackground(bg);
        btn.setLayoutParams(new LinearLayout.LayoutParams(m.F, m.dp(42)));
        return btn;
    }

    private LinearLayout makeSongCard(int trackIndex, boolean compactSubtitle) {
        MediaItem item = m.songs.get(trackIndex);
        boolean active = trackIndex == m.selected;
        boolean liked = m.prefs.getBoolean(item.mediaId, false);
        boolean playing = active && m.player != null && m.player.isPlaying();
        boolean movie = item.mediaMetadata.mediaType == MediaMetadata.MEDIA_TYPE_VIDEO;

        LinearLayout card = m.line(false);
        card.setLayoutParams(new LinearLayout.LayoutParams(m.F, m.dp(68)));
        card.setBackground(cardBg(active, 15));
        card.setPadding(m.dp(9), m.dp(8), m.dp(6), m.dp(8));
        card.setClickable(true);

        if (active) {
            Main.Icon wave = m.add(card, m.icon(playing ? "Wave" : "Play", 22, m.ORANGE, m::toggle), 48, 48, 0);
            wave.setBackground(m.pill(m.SOFT, 10));
        } else {
            m.bindArt(m.add(card, m.art(10), 48, 48, 0), trackIndex);
        }
        m.gap(card, 11);

        LinearLayout info = m.add(card, m.line(true), 0, m.F, 1);
        TextView t = m.add(info, m.label(titleName(item), 15, active ? m.ORANGE : m.WHITE), m.F, 24, 0);
        t.setTypeface(m.bold);
        String sub = (movie ? "Video · " : "") + artistName(item);
        if (!compactSubtitle) sub += " · " + albumName(item);
        m.add(info, m.label(sub, 12, m.MUTED), m.F, 18, 0);

        Main.Icon heart = m.add(card, m.icon(liked ? "Liked" : "Like", 19, liked ? m.ORANGE : m.MUTED,
            () -> m.toggleLike(trackIndex)), 40, 44, 0);
        heart.setContentDescription(liked ? "Unlike" : "Like");

        card.setOnClickListener(v -> m.playFromBrowser(trackIndex));
        return card;
    }

    private LinearLayout makeOnlineSongCard(OnlineMusic.Song song) {
        LinearLayout card = m.line(false);
        card.setLayoutParams(new LinearLayout.LayoutParams(m.F, m.dp(68)));
        card.setBackground(cardBg(false, 15));
        card.setPadding(m.dp(9), m.dp(8), m.dp(8), m.dp(8));
        card.setClickable(true);

        ImageView art = m.add(card, m.art(10), 48, 48, 0);
        m.bindArt(art, remoteArtItem("yt:" + song.id, song.image));
        m.gap(card, 11);

        LinearLayout info = m.add(card, m.line(true), 0, m.F, 1);
        TextView t = m.add(info, m.label(song.title, 15, m.WHITE), m.F, 24, 0);
        t.setTypeface(m.bold);
        String sub = song.artist + (song.album.isEmpty() ? "" : " · " + song.album);
        if (song.duration > 0) sub += " · " + m.time(song.duration * 1000L);
        m.add(info, m.label(sub, 12, m.MUTED), m.F, 18, 0);

        TextView badge = m.add(card, m.label("ONLINE", 9, m.ORANGE), m.W, 20, 0);
        badge.setTypeface(m.bold);
        badge.setGravity(CENTER);
        badge.setPadding(m.dp(6), 0, m.dp(6), 0);
        badge.setBackground(m.pill(0xff232a18, 8));
        m.gap(card, 4);

        card.setOnClickListener(v -> m.playOnline(song));
        return card;
    }

    private LinearLayout makeVideoCard(YouTubeVideos.Video video) {
        LinearLayout card = m.line(false);
        card.setLayoutParams(new LinearLayout.LayoutParams(m.F, m.dp(82)));
        card.setBackground(cardBg(false, 15));
        card.setPadding(m.dp(8), m.dp(8), m.dp(8), m.dp(8));
        card.setClickable(true);
        FrameLayout artWrap=m.add(card,new FrameLayout(m),116,66,0);
        artWrap.setBackground(m.pill(m.SOFT,10));artWrap.setClipToOutline(true);
        ImageView art=m.layer(artWrap,m.art(10),m.F,m.F,CENTER);
        m.bindArt(art,remoteArtItem("ytvideo:"+video.id,video.thumbnail));
        TextView play=m.layer(artWrap,m.label("▶",18,m.WHITE),28,28,BOTTOM|END);
        play.setGravity(CENTER);play.setBackground(m.pill(0xd9000000,16));
        m.gap(card,10);
        LinearLayout info=m.add(card,m.line(true),0,m.F,1);
        TextView title=m.add(info,m.label(video.title,14,m.WHITE),m.F,37,0);
        title.setMaxLines(2);title.setTypeface(m.bold);
        m.add(info,m.label(video.channel,12,m.MUTED),m.F,19,0);
        m.add(card,m.icon("Play",17,m.ORANGE,null),30,38,0).setClickable(false);
        card.setOnClickListener(v->m.playYouTubeVideo(video));
        return card;
    }

    private LinearLayout makeAlbumCard(AlbumGroup album, int widthDp) {
        LinearLayout card = m.line(true);
        card.setGravity(TOP | START);
        card.setLayoutParams(widthDp > 0
            ? new LinearLayout.LayoutParams(m.dp(widthDp), m.W)
            : new LinearLayout.LayoutParams(0, m.W, 1f));
        card.setBackground(cardBg(false, 16));
        card.setPadding(m.dp(9), m.dp(9), m.dp(9), m.dp(11));
        card.setClickable(true);

        int artH = widthDp > 0 ? widthDp - 18 : 132;
        FrameLayout artWrap = m.add(card, new FrameLayout(m), m.F, artH, 0);
        artWrap.setBackground(m.pill(m.SOFT, 12));
        artWrap.setClipToOutline(true);
        ImageView cover = m.layer(artWrap, m.art(12), m.F, m.F, CENTER);
        bindAlbumArt(cover, album);

        TextView tag = m.layer(artWrap, m.label(album.online ? "ONLINE" : countLabel(album.count()).toUpperCase(Locale.ROOT),
            9, m.BG), m.W, 19, BOTTOM | START);
        tag.setTypeface(m.bold);
        tag.setGravity(CENTER);
        tag.setPadding(m.dp(7), 0, m.dp(7), 0);
        tag.setBackground(m.pill(m.ORANGE, 8));
        ((FrameLayout.LayoutParams) tag.getLayoutParams()).setMargins(m.dp(6), 0, 0, m.dp(6));

        m.gap(card, 8);
        TextView t = m.add(card, m.label(album.title, 14, m.WHITE), m.F, 21, 0);
        t.setTypeface(m.bold);
        String meta = album.artist + (album.year.isEmpty() ? "" : " · " + album.year);
        m.add(card, m.label(meta, 11, m.MUTED), m.F, 17, 0);

        card.setOnClickListener(v -> openAlbum(album));
        return card;
    }

    // Fast sync entry point called by Main.refresh()
    void syncState() {
        updateMiniPlayers();
        if (m.screen == SCREEN_HOME_IDX) {
            updateHomeHero();
            if (renderedHomeVersion != m.dataVersion
                || renderedHomeSelected != m.selected
                || renderedHomeFilter != homeFilter
                || renderedHomeLimit != homeSongLimit) {
                refreshHome();
            }
        } else if (m.screen == SCREEN_SEARCH_IDX) {
            String key = currentSearchKey();
            if (!key.equals(renderedSearchKey)) {
                refreshSearch();
            }
        } else if (m.screen == SCREEN_ALBUM_IDX) {
            refreshAlbumIfDirty();
        }
    }

    private static final int SCREEN_HOME_IDX = Main.SCREEN_HOME;
    private static final int SCREEN_SEARCH_IDX = Main.SCREEN_SEARCH;
    private static final int SCREEN_ALBUM_IDX = Main.SCREEN_ALBUM;

    // ------------------------------------------------------------------------
    // HOME SCREEN
    // ------------------------------------------------------------------------
    private FrameLayout buildHome(FrameLayout root) {
        FrameLayout panel = m.layer(root, new FrameLayout(m), m.F, m.F, CENTER);
        panel.setBackgroundColor(m.BG);

        LinearLayout page = m.line(true);
        page.setPadding(m.dp(16), m.dp(6), m.dp(16), m.dp(4));
        panel.addView(page, new FrameLayout.LayoutParams(m.F, m.F));

        // Top Bar
        LinearLayout top = m.add(page, m.line(false), m.F, 50, 0);
        m.mark = m.add(top, m.icon("Hippo", 34, m.ORANGE, null), 38, 40, 0);
        TextView brand = m.add(top, m.label("HIPPO", 20, m.WHITE), 0, m.F, 1);
        brand.setTypeface(m.bold);
        brand.setLetterSpacing(.08f);
        m.add(top, m.icon("Search", 22, m.WHITE, () -> m.openSearchPage("", 0)), 44, 44, 0);
        m.add(top, m.icon("Equalizer", 22, m.ORANGE, m::showMixer), 44, 44, 0);

        ScrollView scroll = m.add(page, new ScrollView(m), m.F, 0, 1);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        LinearLayout content = m.line(true);
        scroll.addView(content, new ScrollView.LayoutParams(m.F, m.W));

        // Clickable Search Bar (opens dedicated Search page)
        m.gap(content, 4);
        LinearLayout searchBar = m.add(content, m.line(false), m.F, 46, 0);
        GradientDrawable sbg = m.pill(m.PANEL, 14);
        sbg.setStroke(m.dp(1), 0xff2b2b34);
        searchBar.setBackground(sbg);
        searchBar.setPadding(m.dp(14), 0, m.dp(14), 0);
        searchBar.setClickable(true);
        m.add(searchBar, m.icon("Search", 19, m.ORANGE, null), 24, 24, 0).setClickable(false);
        m.gap(searchBar, 10);
        TextView hint = m.add(searchBar, m.label("Search songs, artists or albums...", 13, m.MUTED), 0, m.F, 1);
        View.OnClickListener openSearch = v -> m.openSearchPage("", 0);
        searchBar.setOnClickListener(openSearch);
        hint.setOnClickListener(openSearch);

        // Featured Banner
        m.gap(content, 14);
        FrameLayout hero = m.add(content, new FrameLayout(m), m.F, 190, 0);
        hero.setBackground(m.pill(m.SOFT, 22));
        hero.setClipToOutline(true);
        homeHeroArt = m.layer(hero, m.art(22), m.F, m.F, CENTER);
        View scrim = new View(m);
        scrim.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{0xee0c0c0e, 0xbb0c0c0e, 0x260c0c0e}));
        m.layer(hero, scrim, m.F, m.F, CENTER);

        LinearLayout heroText = m.layer(hero, m.line(true), m.F, m.F, START | CENTER_VERTICAL);
        heroText.setGravity(CENTER_VERTICAL | START);
        heroText.setPadding(m.dp(18), m.dp(14), m.dp(18), m.dp(14));
        homeHeroBadge = m.add(heroText, m.label("FEATURED", 11, m.ORANGE), m.W, 20, 0);
        homeHeroBadge.setTypeface(m.bold);
        homeHeroBadge.setLetterSpacing(.10f);
        m.gap(heroText, 4);
        homeHeroTitle = m.add(heroText, m.label("", 28, m.WHITE), m.F, 36, 0);
        homeHeroTitle.setTypeface(m.title);
        homeHeroMeta = m.add(heroText, m.label("", 13, 0xffdedee4), m.F, 22, 0);
        m.gap(heroText, 14);
        homeHeroAction = m.add(heroText, m.chip("▶   Play Now", () -> {
            if (m.player != null && !m.player.isPlaying()) m.toggle();
            m.showPlayerScreen();
        }), m.W, 38, 0);
        homeHeroAction.setTextColor(m.BG);
        homeHeroAction.setBackground(m.pill(m.ORANGE, 20));
        homeHeroAction.setPadding(m.dp(16), 0, m.dp(16), 0);
        hero.setOnClickListener(v -> m.showPlayerScreen());

        // Recently Played Section (Horizontal Cards)
        m.gap(content, 18);
        sectionHeader(content, "Recently Played", "See all ›", () -> m.openSearchPage("", 1));
        m.gap(content, 6);
        HorizontalScrollView recentScroll = m.add(content, new HorizontalScrollView(m), m.F, m.W, 0);
        recentScroll.setHorizontalScrollBarEnabled(false);
        recentScroll.setOverScrollMode(OVER_SCROLL_NEVER);
        recentRow = m.line(false);
        recentRow.setGravity(TOP | START);
        recentScroll.addView(recentRow, new HorizontalScrollView.LayoutParams(m.W, m.W));

        // Albums Section (Horizontal Album Cards)
        m.gap(content, 18);
        sectionHeader(content, "Albums", "See all ›", () -> m.openSearchPage("", 2));
        m.gap(content, 6);
        HorizontalScrollView albumsScroll = m.add(content, new HorizontalScrollView(m), m.F, m.W, 0);
        albumsScroll.setHorizontalScrollBarEnabled(false);
        albumsScroll.setOverScrollMode(OVER_SCROLL_NEVER);
        homeAlbumsRow = m.line(false);
        homeAlbumsRow.setGravity(TOP | START);
        albumsScroll.addView(homeAlbumsRow, new HorizontalScrollView.LayoutParams(m.W, m.W));

        // Your Songs (All songs in cards, paginated for buttery smooth scroll)
        m.gap(content, 20);
        homeSongsCount = sectionHeader(content, "Your Songs", "", null);
        m.gap(content, 6);
        LinearLayout filterRow = m.add(content, m.line(false), m.F, 36, 0);
        String[] filterNames = {"All", "Audio", "Video", "Liked"};
        for (int i = 0; i < 4; i++) {
            final int f = i;
            homeFilters[i] = m.add(filterRow, m.chip(filterNames[i], () -> {
                if (homeFilter == f) return;
                homeFilter = f;
                homeSongLimit = HOME_PAGE_SIZE;
                refreshHome();
            }), 0, 34, 1);
            if (i < 3) m.gap(filterRow, 6);
        }
        m.gap(content, 10);
        homeSongsList = m.add(content, m.line(true), m.F, m.W, 0);
        m.gap(content, 14);

        buildMiniPlayer(page, 0);
        addBottomNav(page, 0);
        return panel;
    }

    private void updateHomeHero() {
        if (homePanel == null || m.songs.isEmpty()) return;
        int idx = Math.max(0, Math.min(m.songs.size() - 1, m.selected));
        boolean isPlaying = m.player != null && m.player.isPlaying();
        if (idx == renderedHeroSelected && isPlaying == renderedHeroPlaying) return;
        renderedHeroSelected = idx;
        renderedHeroPlaying = isPlaying;

        MediaItem current = m.songs.get(idx);
        m.bindArt(homeHeroArt, idx);
        homeHeroBadge.setText(isPlaying ? "NOW PLAYING" : "FEATURED TRACK");
        homeHeroTitle.setText(titleName(current));
        homeHeroMeta.setText(artistName(current) + " · " + albumName(current));
        homeHeroAction.setText(isPlaying ? "Open Player" : "▶   Play Now");
    }

    void refreshHome() {
        if (homePanel == null || m.songs.isEmpty()) return;
        updateHomeHero();
        boolean isPlaying = m.player != null && m.player.isPlaying();

        // Recently played horizontal cards (max 10)
        recentRow.removeAllViews();
        ArrayList<Integer> recents = m.getRecentIndices();
        for (int i = 0; i < recents.size(); i++) {
            int idx = recents.get(i);
            MediaItem item = m.songs.get(idx);
            LinearLayout card = m.line(true);
            card.setGravity(TOP | START);
            card.setLayoutParams(new LinearLayout.LayoutParams(m.dp(128), m.W));
            card.setBackground(cardBg(idx == m.selected, 15));
            card.setPadding(m.dp(8), m.dp(8), m.dp(8), m.dp(10));
            card.setClickable(true);

            FrameLayout artWrap = m.add(card, new FrameLayout(m), m.F, 110, 0);
            artWrap.setBackground(m.pill(m.SOFT, 11));
            artWrap.setClipToOutline(true);
            ImageView img = m.layer(artWrap, m.art(11), m.F, m.F, CENTER);
            m.bindArt(img, idx);
            FrameLayout badge = m.layer(artWrap, new FrameLayout(m), 26, 26, BOTTOM | END);
            boolean activePlaying = idx == m.selected && isPlaying;
            badge.setBackground(m.pill(activePlaying ? m.ORANGE : 0xcc101014, 13));
            ((FrameLayout.LayoutParams) badge.getLayoutParams()).setMargins(0, 0, m.dp(6), m.dp(6));
            m.layer(badge, m.icon(activePlaying ? "Wave" : "Play", 12,
                activePlaying ? m.BG : m.ORANGE, null), 14, 14, CENTER).setClickable(false);

            m.gap(card, 7);
            TextView t = m.add(card, m.label(titleName(item), 13, idx == m.selected ? m.ORANGE : m.WHITE), m.F, 20, 0);
            t.setTypeface(m.bold);
            m.add(card, m.label(artistName(item), 11, m.MUTED), m.F, 16, 0);
            card.setOnClickListener(v -> m.playFromBrowser(idx));

            recentRow.addView(card);
            if (i < recents.size() - 1) m.gap(recentRow, 9);
        }

        // Albums horizontal cards (cached, max 12 on Home)
        homeAlbumsRow.removeAllViews();
        ArrayList<AlbumGroup> albums = allLocalAlbums();
        int albumShow = Math.min(12, albums.size());
        for (int i = 0; i < albumShow; i++) {
            homeAlbumsRow.addView(makeAlbumCard(albums.get(i), 146));
            if (i < albumShow - 1) m.gap(homeAlbumsRow, 10);
        }

        // Home filter chips
        for (int i = 0; i < 4; i++) {
            homeFilters[i].setBackground(m.pill(i == homeFilter ? m.ORANGE : m.SOFT, 18));
            homeFilters[i].setTextColor(i == homeFilter ? m.BG : m.WHITE);
        }

        // Your Songs vertical cards (paginated for instant render & smooth scroll)
        homeSongsList.removeAllViews();
        int totalMatched = 0;
        int rendered = 0;
        for (int i = 0; i < m.songs.size(); i++) {
            MediaItem item = m.songs.get(i);
            boolean movie = item.mediaMetadata.mediaType == MediaMetadata.MEDIA_TYPE_VIDEO;
            if (homeFilter == 1 && movie || homeFilter == 2 && !movie
                || homeFilter == 3 && !m.prefs.getBoolean(item.mediaId, false)) continue;
            totalMatched++;
            if (rendered < homeSongLimit) {
                homeSongsList.addView(makeSongCard(i, false));
                m.gap(homeSongsList, 8);
                rendered++;
            }
        }
        homeSongsCount.setText(countLabel(totalMatched));
        if (totalMatched == 0) {
            TextView empty = m.add(homeSongsList, m.label("No tracks in this filter yet", 13, m.MUTED), m.F, 56, 0);
            empty.setGravity(CENTER);
        } else if (totalMatched > rendered) {
            int more = totalMatched - rendered;
            homeSongsList.addView(makeShowMoreButton("Show more songs (" + more + " remaining)", () -> {
                homeSongLimit += HOME_PAGE_SIZE;
                refreshHome();
            }));
        }

        renderedHomeVersion = m.dataVersion;
        renderedHomeSelected = m.selected;
        renderedHomeFilter = homeFilter;
        renderedHomeLimit = homeSongLimit;
        updateMiniPlayers();
    }

    // ------------------------------------------------------------------------
    // DEDICATED SEARCH PAGE
    // ------------------------------------------------------------------------
    private FrameLayout buildSearch(FrameLayout root) {
        FrameLayout panel = m.layer(root, new FrameLayout(m), m.F, m.F, CENTER);
        panel.setBackgroundColor(m.BG);

        LinearLayout page = m.line(true);
        page.setPadding(m.dp(16), m.dp(6), m.dp(16), m.dp(4));
        panel.addView(page, new FrameLayout.LayoutParams(m.F, m.F));

        // Top Search Header with Back button
        LinearLayout top = m.add(page, m.line(false), m.F, 52, 0);
        m.add(top, m.icon("Back", 24, m.WHITE, m::popScreen), 40, 44, 0);
        m.gap(top, 4);

        LinearLayout inputWrap = m.add(top, m.line(false), 0, 44, 1);
        GradientDrawable ibg = m.pill(m.PANEL, 14);
        ibg.setStroke(m.dp(1), 0xff32323c);
        inputWrap.setBackground(ibg);
        inputWrap.setPadding(m.dp(12), 0, m.dp(6), 0);
        m.add(inputWrap, m.icon("Search", 18, m.ORANGE, null), 22, 22, 0).setClickable(false);
        m.gap(inputWrap, 8);

        searchInput = m.add(inputWrap, new EditText(m), 0, m.F, 1);
        searchInput.setHint("Search songs, artists, albums or videos...");
        searchInput.setHintTextColor(m.MUTED);
        searchInput.setTextColor(m.WHITE);
        searchInput.setTextSize(14);
        searchInput.setSingleLine();
        searchInput.setBackgroundColor(Color.TRANSPARENT);
        searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchInput.setOnEditorActionListener((v, id, ev) -> {
            if (id == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard();
                if(mediaMode==1)runVideoSearch();else runOnlineSearch();
                return true;
            }
            return false;
        });
        searchClear = m.add(inputWrap, m.icon("Close", 16, m.MUTED, () -> searchInput.setText("")), 34, 34, 0);
        searchClear.setVisibility(GONE);

        searchInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) {
                String q = e.toString().trim();
                searchClear.setVisibility(q.isEmpty() ? GONE : VISIBLE);
                searchSongLimit = SEARCH_SONG_PAGE;
                searchAlbumLimit = SEARCH_ALBUM_PAGE;
                m.handler.removeCallbacks(localSearchTask);
                m.handler.removeCallbacks(onlineSearchTask);
                m.handler.removeCallbacks(videoSearchTask);
                if (!q.equals(lastOnlineQuery)) {
                    onlineSongs.clear();
                    onlineAlbums.clear();
                    searchingOnline = false;
                    lastOnlineFailed = false;
                }
                if(!q.equals(lastVideoQuery))onlineVideos.clear();
                if (q.isEmpty()) {
                    refreshSearch();
                } else {
                    m.handler.postDelayed(localSearchTask, 80);
                    if(mediaMode==1){
                        searchingOnline=true;
                        m.handler.postDelayed(videoSearchTask,450);
                    }else if (searchTab != 3) {
                        searchingOnline = true;
                        m.handler.postDelayed(onlineSearchTask, 450);
                    }
                }
            }
        });

        // Primary Music / Video filters.
        m.gap(page, 10);
        LinearLayout mediaRow=m.add(page,m.line(false),m.F,40,0);
        String[] mediaNames={"Music","Video"};
        for(int i=0;i<2;i++){
            final int tab = i;
            mediaFilters[i]=m.add(mediaRow,m.chip(mediaNames[i],()->setMediaMode(tab)),0,36,1);
            if(i==0)m.gap(mediaRow,8);
        }
        musicTabsRow=m.add(page,m.line(false),m.F,36,0);
        String[] tabNames={"All","Songs","Albums","Liked"};
        for(int i=0;i<4;i++){
            final int tab=i;
            searchTabs[i]=m.add(musicTabsRow,m.chip(tabNames[i],()->{
                if(searchTab==tab)return;
                searchTab=tab;refreshSearch();
                String q=searchInput.getText().toString().trim();
                if(!q.isEmpty()&&tab!=3&&!q.equals(lastOnlineQuery))runOnlineSearch();
            }),0,32,1);
            if(i<3)m.gap(musicTabsRow,5);
        }

        m.gap(page, 8);
        searchStatus = m.add(page, m.label("", 12, m.MUTED), m.F, 22, 0);
        m.gap(page, 4);

        ScrollView scroll = m.add(page, new ScrollView(m), m.F, 0, 1);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        searchResults = m.line(true);
        scroll.addView(searchResults, new ScrollView.LayoutParams(m.F, m.W));

        buildMiniPlayer(page, 1);
        addBottomNav(page, 1);
        return panel;
    }

    private String currentSearchKey() {
        return mediaMode + "|" + searchTab + "|" + searchInput.getText().toString().trim().toLowerCase(Locale.ROOT)
            + "|" + m.dataVersion + "|" + m.selected
            + "|" + onlineSongs.size() + "|" + onlineAlbums.size() + "|" + onlineVideos.size()
            + "|" + lastVideoQuery
            + "|" + (searchingOnline ? 1 : 0) + "|" + (lastOnlineFailed ? 1 : 0)
            + "|" + searchSongLimit + "|" + searchAlbumLimit;
    }

    private void setMediaMode(int mode){
        if(mediaMode==mode)return;
        mediaMode=mode;
        m.handler.removeCallbacks(onlineSearchTask);
        m.handler.removeCallbacks(videoSearchTask);
        refreshSearch();
        String q=searchInput.getText().toString().trim();
        if(!q.isEmpty())m.handler.postDelayed(mode==1?videoSearchTask:onlineSearchTask,120);
    }

    void prepareSearch(String initialQuery, int tab) {
        searchTab = tab;
        if (initialQuery != null && !initialQuery.equals(searchInput.getText().toString())) {
            searchInput.setText(initialQuery);
        } else {
            refreshSearch();
        }
        if (initialQuery == null || initialQuery.isEmpty()) {
            searchInput.requestFocus();
            searchInput.post(() -> {
                InputMethodManager imm = m.getSystemService(InputMethodManager.class);
                if (imm != null && searchPanel.getVisibility() == VISIBLE) {
                    imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
                }
            });
        }
    }

    private void runOnlineSearch() {
        String q = searchInput.getText().toString().trim();
        if (q.isEmpty() || mediaMode != 0 || searchTab == 3) return;
        lastOnlineQuery = q;
        searchingOnline = true;
        lastOnlineFailed = false;
        refreshSearch();
        m.onlineWorker.execute(() -> {
            ArrayList<OnlineMusic.Song> foundSongs = new ArrayList<>();
            ArrayList<OnlineMusic.Album> foundAlbums = new ArrayList<>();
            boolean ok = false;
            try { foundSongs = OnlineMusic.search(m, q); ok = true; } catch (Throwable ignored) {}
            try { foundAlbums = OnlineMusic.searchAlbums(m, q); ok = true; } catch (Throwable ignored) {}
            final ArrayList<OnlineMusic.Song> fs = foundSongs;
            final ArrayList<OnlineMusic.Album> fa = foundAlbums;
            final boolean onlineOk = ok;
            m.handler.post(() -> {
                if (m.isDestroyed() || mediaMode != 0 || !q.equals(searchInput.getText().toString().trim())) return;
                searchingOnline = false;
                lastOnlineFailed = !onlineOk;
                onlineSongs.clear();
                onlineSongs.addAll(fs);
                onlineAlbums.clear();
                onlineAlbums.addAll(fa);
                refreshSearch();
            });
        });
    }

    private void runVideoSearch(){
        String q=searchInput.getText().toString().trim();
        if(q.isEmpty()||mediaMode!=1)return;
        String key=m.prefs.getString("youtubeApiKey","").trim();
        if(key.isEmpty()){
            searchingOnline=false;lastOnlineFailed=false;refreshSearch();
            m.requestYouTubeApiKey(()->{
                if(mediaMode==1&&q.equals(searchInput.getText().toString().trim()))runVideoSearch();
            });
            return;
        }
        lastVideoQuery=q;searchingOnline=true;lastOnlineFailed=false;refreshSearch();
        m.onlineWorker.execute(()->{
            ArrayList<YouTubeVideos.Video> found=null;
            try{found=YouTubeVideos.search(m,q,key);}catch(Throwable ignored){}
            final ArrayList<YouTubeVideos.Video> result=found;
            m.handler.post(()->{
                if(m.isDestroyed()||mediaMode!=1||!q.equals(searchInput.getText().toString().trim()))return;
                searchingOnline=false;lastOnlineFailed=result==null;
                onlineVideos.clear();if(result!=null)onlineVideos.addAll(result);
                refreshSearch();
            });
        });
    }

    private void addAlbumGrid(LinearLayout parent, ArrayList<AlbumGroup> albums, int limit) {
        int show = Math.min(limit, albums.size());
        for (int i = 0; i < show; i += 2) {
            LinearLayout row = m.add(parent, m.line(false), m.F, m.W, 0);
            row.setGravity(TOP);
            row.addView(makeAlbumCard(albums.get(i), 0));
            m.gap(row, 10);
            if (i + 1 < show) {
                row.addView(makeAlbumCard(albums.get(i + 1), 0));
            } else {
                row.addView(new View(m), new LinearLayout.LayoutParams(0, m.dp(10), 1f));
            }
            m.gap(parent, 10);
        }
        if (albums.size() > show) {
            int more = albums.size() - show;
            parent.addView(makeShowMoreButton("Show more albums (" + more + " remaining)", () -> {
                searchAlbumLimit += SEARCH_ALBUM_PAGE;
                refreshSearch();
            }));
            m.gap(parent, 10);
        }
    }

    void refreshSearch() {
        if (searchPanel == null) return;
        musicTabsRow.setVisibility(mediaMode==0?VISIBLE:GONE);
        for(int i=0;i<2;i++){
            mediaFilters[i].setBackground(m.pill(i==mediaMode?m.ORANGE:m.SOFT,18));
            mediaFilters[i].setTextColor(i==mediaMode?m.BG:m.WHITE);
        }
        for (int i = 0; i < 4; i++) {
            searchTabs[i].setBackground(m.pill(i == searchTab ? m.ORANGE : m.SOFT, 18));
            searchTabs[i].setTextColor(i == searchTab ? m.BG : m.WHITE);
        }
        String rawQuery = searchInput.getText().toString().trim();
        String q = rawQuery.toLowerCase(Locale.ROOT);
        searchResults.removeAllViews();

        ArrayList<Integer> matchedSongs = new ArrayList<>();
        for (int i = 0; i < m.songs.size(); i++) {
            MediaItem item = m.songs.get(i);
            if(mediaMode==1)continue;
            if (searchTab == 3 && !m.prefs.getBoolean(item.mediaId, false)) continue;
            String hay = (titleName(item) + " " + artistName(item) + " " + albumName(item)).toLowerCase(Locale.ROOT);
            if (q.isEmpty() || hay.contains(q)) matchedSongs.add(i);
        }

        ArrayList<AlbumGroup> matchedAlbums = new ArrayList<>();
        if (mediaMode==0&&(searchTab == 0 || searchTab == 2)) {
            matchedAlbums.addAll(localAlbums(q));
            if (!q.isEmpty()) {
                for (OnlineMusic.Album a : onlineAlbums) {
                    AlbumGroup g = new AlbumGroup("ytalbum:" + a.id, a.title, a.artist, a.year, a.image, a.id, true);
                    g.onlineTracks.addAll(a.tracks);
                    matchedAlbums.add(g);
                }
            }
        }

        int totalSongs = matchedSongs.size() + (searchTab == 3 || q.isEmpty() ? 0 : onlineSongs.size());
        int totalAlbums = matchedAlbums.size();
        String suffix = searchingOnline ? " · Searching online…" : (lastOnlineFailed ? " · Offline" : "");

        if(mediaMode==1){
            searchStatus.setText("Videos · "+onlineVideos.size()+suffix);
            if(onlineVideos.isEmpty()){
                String message=searchingOnline?"Searching YouTube videos…":m.prefs.getString("youtubeApiKey","").isEmpty()
                    ?"Add a YouTube Data API key to search videos":lastOnlineFailed
                    ?"Video search failed. Check the API key and internet connection."
                    :q.isEmpty()?"Search for a video":"No videos match your search";
                addEmpty(searchResults,message);
            }else{
                for(YouTubeVideos.Video result:onlineVideos){searchResults.addView(makeVideoCard(result));m.gap(searchResults,8);}
            }
        } else if (searchTab == 2) {
            searchStatus.setText("Albums · " + totalAlbums + suffix);
            if (matchedAlbums.isEmpty()) {
                addEmpty(searchResults, q.isEmpty() ? "No albums found" : "No albums match \"" + rawQuery + "\"");
            } else {
                addAlbumGrid(searchResults, matchedAlbums, searchAlbumLimit);
            }
        } else if (searchTab == 1 || searchTab == 3) {
            String lbl = searchTab == 3 ? "Liked songs · " : "Songs · ";
            searchStatus.setText(lbl + totalSongs + (searchTab == 1 ? suffix : ""));
            if (matchedSongs.isEmpty() && (searchTab == 3 || q.isEmpty() || onlineSongs.isEmpty())) {
                addEmpty(searchResults, searchTab == 3 ? "No liked songs yet" : "No songs match your search");
            } else {
                int show = Math.min(searchSongLimit, matchedSongs.size());
                for (int i = 0; i < show; i++) {
                    searchResults.addView(makeSongCard(matchedSongs.get(i), false));
                    m.gap(searchResults, 8);
                }
                if (matchedSongs.size() > show) {
                    int more = matchedSongs.size() - show;
                    searchResults.addView(makeShowMoreButton("Show more songs (" + more + " remaining)", () -> {
                        searchSongLimit += SEARCH_SONG_PAGE;
                        refreshSearch();
                    }));
                    m.gap(searchResults, 8);
                }
                if (searchTab == 1 && !q.isEmpty() && !onlineSongs.isEmpty()) {
                    m.gap(searchResults, 8);
                    sectionHeader(searchResults, "Online Results", onlineSongs.size() + " tracks", null);
                    m.gap(searchResults, 4);
                    for (OnlineMusic.Song s : onlineSongs) {
                        searchResults.addView(makeOnlineSongCard(s));
                        m.gap(searchResults, 8);
                    }
                }
            }
        } else {
            searchStatus.setText((q.isEmpty() ? "Browse Library · " : "Results · ")
                + totalSongs + " songs, " + totalAlbums + " albums" + suffix);
            if (!matchedAlbums.isEmpty()) {
                sectionHeader(searchResults, "Albums", totalAlbums > 2 ? "See all ›" : countLabel(totalAlbums),
                    totalAlbums > 2 ? () -> { searchTab = 2; refreshSearch(); } : null);
                m.gap(searchResults, 6);
                addAlbumGrid(searchResults, matchedAlbums, q.isEmpty() ? 4 : 6);
                m.gap(searchResults, 4);
            }
            if (!matchedSongs.isEmpty()) {
                sectionHeader(searchResults, q.isEmpty() ? "All Songs" : "Songs", countLabel(matchedSongs.size()), null);
                m.gap(searchResults, 6);
                int show = Math.min(searchSongLimit, matchedSongs.size());
                for (int i = 0; i < show; i++) {
                    searchResults.addView(makeSongCard(matchedSongs.get(i), false));
                    m.gap(searchResults, 8);
                }
                if (matchedSongs.size() > show) {
                    int more = matchedSongs.size() - show;
                    searchResults.addView(makeShowMoreButton("Show more songs (" + more + " remaining)", () -> {
                        searchSongLimit += SEARCH_SONG_PAGE;
                        refreshSearch();
                    }));
                    m.gap(searchResults, 8);
                }
            }
            if (!q.isEmpty() && !onlineSongs.isEmpty()) {
                m.gap(searchResults, 8);
                sectionHeader(searchResults, "Online Songs", onlineSongs.size() + " tracks", null);
                m.gap(searchResults, 6);
                for (OnlineMusic.Song s : onlineSongs) {
                    searchResults.addView(makeOnlineSongCard(s));
                    m.gap(searchResults, 8);
                }
            }
            if (matchedAlbums.isEmpty() && matchedSongs.isEmpty() && (q.isEmpty() || onlineSongs.isEmpty())) {
                addEmpty(searchResults, searchingOnline ? "Searching…" : "No matching songs or albums");
            }
        }
        m.gap(searchResults, 12);
        renderedSearchKey = currentSearchKey();
        updateMiniPlayers();
    }

    private void addEmpty(LinearLayout parent, String text) {
        TextView empty = m.add(parent, m.label(text, 14, m.MUTED), m.F, 120, 0);
        empty.setGravity(CENTER);
    }

    // ------------------------------------------------------------------------
    // ALBUM DETAIL PAGE
    // ------------------------------------------------------------------------
    private FrameLayout buildAlbum(FrameLayout root) {
        FrameLayout panel = m.layer(root, new FrameLayout(m), m.F, m.F, CENTER);
        panel.setBackgroundColor(m.BG);

        LinearLayout page = m.line(true);
        page.setPadding(m.dp(16), m.dp(6), m.dp(16), m.dp(4));
        panel.addView(page, new FrameLayout.LayoutParams(m.F, m.F));

        LinearLayout top = m.add(page, m.line(false), m.F, 50, 0);
        m.add(top, m.icon("Back", 24, m.WHITE, m::popScreen), 40, 44, 0);
        m.gap(top, 4);
        TextView header = m.add(top, m.label("Album", 18, m.WHITE), 0, m.F, 1);
        header.setTypeface(m.bold);
        m.add(top, m.icon("Search", 21, m.WHITE, () -> m.openSearchPage("", 2)), 44, 44, 0);

        ScrollView scroll = m.add(page, new ScrollView(m), m.F, 0, 1);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        LinearLayout content = m.line(true);
        scroll.addView(content, new ScrollView.LayoutParams(m.F, m.W));

        m.gap(content, 10);
        LinearLayout hero = m.add(content, m.line(true), m.F, m.W, 0);
        hero.setGravity(CENTER_HORIZONTAL);
        GradientDrawable hbg = m.pill(m.PANEL, 22);
        hbg.setStroke(m.dp(1), 0xff282830);
        hero.setBackground(hbg);
        hero.setPadding(m.dp(18), m.dp(20), m.dp(18), m.dp(18));

        albumCover = m.add(hero, m.art(18), 156, 156, 0);
        m.gap(hero, 14);
        albumTitle = m.add(hero, m.label("", 23, m.WHITE), m.F, 30, 0);
        albumTitle.setGravity(CENTER);
        albumTitle.setTypeface(m.bold);
        albumArtist = m.add(hero, m.label("", 14, m.MUTED), m.F, 22, 0);
        albumArtist.setGravity(CENTER);
        m.gap(hero, 6);
        albumMeta = m.add(hero, m.label("", 11, m.ORANGE), m.W, 24, 0);
        albumMeta.setTypeface(m.bold);
        albumMeta.setGravity(CENTER);
        albumMeta.setPadding(m.dp(12), 0, m.dp(12), 0);
        albumMeta.setBackground(m.pill(0xff232a18, 12));

        m.gap(hero, 16);
        LinearLayout actions = m.add(hero, m.line(false), m.F, 44, 0);
        TextView playBtn = m.add(actions, m.chip("▶   Play All", () -> playCurrentAlbum(false)), 0, 42, 1);
        playBtn.setTextColor(m.BG);
        playBtn.setBackground(m.pill(m.ORANGE, 22));
        m.gap(actions, 10);
        TextView shuffleBtn = m.add(actions, m.chip("Shuffle", () -> playCurrentAlbum(true)), 0, 42, 1);
        shuffleBtn.setTextColor(m.WHITE);
        shuffleBtn.setBackground(m.pill(m.SOFT, 22));

        m.gap(content, 18);
        sectionHeader(content, "Tracks", null, null);
        m.gap(content, 6);
        albumTracksBox = m.add(content, m.line(true), m.F, m.W, 0);
        m.gap(content, 12);

        buildMiniPlayer(page, 2);
        addBottomNav(page, 2);
        return panel;
    }

    void openAlbum(AlbumGroup album) {
        currentAlbum = album;
        albumLoading = album.online && album.onlineTracks.isEmpty();
        hideKeyboard();
        refreshAlbum();
        m.showAlbumScreen();
        if (albumLoading) {
            final String browseId = album.browseId;
            m.onlineWorker.execute(() -> {
                OnlineMusic.Album fetched = null;
                try { fetched = OnlineMusic.albumTracks(m, browseId); } catch (Throwable ignored) {}
                final OnlineMusic.Album result = fetched;
                m.handler.post(() -> {
                    if (m.isDestroyed() || currentAlbum == null || !browseId.equals(currentAlbum.browseId)) return;
                    albumLoading = false;
                    if (result != null) {
                        currentAlbum.onlineTracks.clear();
                        currentAlbum.onlineTracks.addAll(result.tracks);
                    }
                    refreshAlbum();
                });
            });
        }
    }

    private void playCurrentAlbum(boolean shuffle) {
        if (currentAlbum == null) return;
        if (currentAlbum.online) {
            if (currentAlbum.onlineTracks.isEmpty()) return;
            ArrayList<OnlineMusic.Song> tracks = new ArrayList<>(currentAlbum.onlineTracks);
            int startIndex = shuffle ? new Random().nextInt(tracks.size()) : 0;
            m.playOnlineAlbum(tracks, startIndex, shuffle);
            return;
        }
        if (currentAlbum.localIndices.isEmpty()) return;
        int startIndex = shuffle
            ? currentAlbum.localIndices.get(new Random().nextInt(currentAlbum.localIndices.size()))
            : currentAlbum.localIndices.get(0);
        if (m.player != null) m.player.setShuffleModeEnabled(shuffle);
        m.playFromBrowser(startIndex);
    }

    private void refreshAlbumIfDirty() {
        if (currentAlbum == null) return;
        boolean playing = m.player != null && m.player.isPlaying();
        if (currentAlbum.key.equals(renderedAlbumKey)
            && renderedAlbumVersion == m.dataVersion
            && renderedAlbumSelected == m.selected
            && renderedAlbumPlaying == playing
            && renderedAlbumLoading == albumLoading
            && renderedAlbumCount == currentAlbum.count()) return;
        refreshAlbum();
    }

    void refreshAlbum() {
        if (albumPanel == null || currentAlbum == null) return;
        boolean isPlaying = m.player != null && m.player.isPlaying();
        bindAlbumArt(albumCover, currentAlbum);
        albumTitle.setText(currentAlbum.title);
        albumArtist.setText(currentAlbum.artist);
        String meta = albumLoading ? "Loading tracks…" : countLabel(currentAlbum.count());
        if (!currentAlbum.year.isEmpty()) meta += " · " + currentAlbum.year;
        meta += currentAlbum.online ? " · Online" : " · Local";
        albumMeta.setText(meta);

        albumTracksBox.removeAllViews();
        if (albumLoading) {
            addEmpty(albumTracksBox, "Loading songs in this album…");
        } else if (currentAlbum.online) {
            if (currentAlbum.onlineTracks.isEmpty()) {
                addEmpty(albumTracksBox, "Could not load album tracks. Check internet and try again.");
            } else {
                for (int i = 0; i < currentAlbum.onlineTracks.size(); i++) {
                    final int pos = i;
                    OnlineMusic.Song s = currentAlbum.onlineTracks.get(i);
                    LinearLayout card = m.line(false);
                    card.setLayoutParams(new LinearLayout.LayoutParams(m.F, m.dp(64)));
                    card.setBackground(cardBg(false, 14));
                    card.setPadding(m.dp(12), m.dp(6), m.dp(10), m.dp(6));
                    card.setClickable(true);

                    TextView num = m.add(card, m.label(String.format(Locale.ROOT, "%02d", i + 1), 13, m.MUTED), 28, m.F, 0);
                    num.setTypeface(m.bold);
                    num.setGravity(CENTER);
                    m.gap(card, 8);

                    LinearLayout info = m.add(card, m.line(true), 0, m.F, 1);
                    TextView t = m.add(info, m.label(s.title, 15, m.WHITE), m.F, 22, 0);
                    t.setTypeface(m.bold);
                    String sub = s.artist + (s.duration > 0 ? " · " + m.time(s.duration * 1000L) : "");
                    m.add(info, m.label(sub, 12, m.MUTED), m.F, 17, 0);

                    m.add(card, m.icon("Play", 18, m.ORANGE, null), 36, 40, 0).setClickable(false);
                    card.setOnClickListener(v -> m.playOnlineAlbum(currentAlbum.onlineTracks, pos, false));
                    albumTracksBox.addView(card);
                    m.gap(albumTracksBox, 7);
                }
            }
        } else {
            for (int i = 0; i < currentAlbum.localIndices.size(); i++) {
                final int trackIdx = currentAlbum.localIndices.get(i);
                MediaItem item = m.songs.get(trackIdx);
                boolean active = trackIdx == m.selected;
                boolean liked = m.prefs.getBoolean(item.mediaId, false);
                boolean playing = active && isPlaying;

                LinearLayout card = m.line(false);
                card.setLayoutParams(new LinearLayout.LayoutParams(m.F, m.dp(64)));
                card.setBackground(cardBg(active, 14));
                card.setPadding(m.dp(10), m.dp(6), m.dp(6), m.dp(6));
                card.setClickable(true);

                TextView num = m.add(card, m.label(String.format(Locale.ROOT, "%02d", i + 1), 13, active ? m.ORANGE : m.MUTED), 28, m.F, 0);
                num.setTypeface(m.bold);
                num.setGravity(CENTER);
                m.gap(card, 6);

                LinearLayout info = m.add(card, m.line(true), 0, m.F, 1);
                TextView t = m.add(info, m.label(titleName(item), 15, active ? m.ORANGE : m.WHITE), m.F, 22, 0);
                t.setTypeface(m.bold);
                m.add(info, m.label(artistName(item), 12, m.MUTED), m.F, 17, 0);

                Main.Icon heart = m.add(card, m.icon(liked ? "Liked" : "Like", 18, liked ? m.ORANGE : m.MUTED,
                    () -> m.toggleLike(trackIdx)), 36, 40, 0);
                heart.setContentDescription(liked ? "Unlike" : "Like");

                m.add(card, m.icon(playing ? "Wave" : "Play", 18, active ? m.ORANGE : m.WHITE,
                    () -> m.playFromBrowser(trackIdx)), 36, 40, 0);

                card.setOnClickListener(v -> m.playFromBrowser(trackIdx));
                albumTracksBox.addView(card);
                m.gap(albumTracksBox, 7);
            }
        }
        renderedAlbumKey = currentAlbum.key;
        renderedAlbumVersion = m.dataVersion;
        renderedAlbumSelected = m.selected;
        renderedAlbumPlaying = isPlaying;
        renderedAlbumLoading = albumLoading;
        renderedAlbumCount = currentAlbum.count();
        updateMiniPlayers();
    }

    void updateMiniPlayers() {
        if (m.songs.isEmpty()) return;
        int idx = Math.max(0, Math.min(m.songs.size() - 1, m.selected));
        String icon = m.player != null && m.player.isPlaying() ? "Pause" : "Play";
        int activeSlot = m.screen == SCREEN_HOME_IDX ? 0 : (m.screen == SCREEN_SEARCH_IDX ? 1 : (m.screen == SCREEN_ALBUM_IDX ? 2 : -1));
        if (activeSlot < 0) return;
        if (lastMiniIdx[activeSlot] == idx && icon.equals(lastMiniIcon[activeSlot])) return;

        lastMiniIdx[activeSlot] = idx;
        lastMiniIcon[activeSlot] = icon;
        MediaItem item = m.songs.get(idx);
        miniTitles[activeSlot].setText(titleName(item));
        miniArtists[activeSlot].setText(artistName(item));
        miniPlays[activeSlot].set(icon);
        m.bindArt(miniArts[activeSlot], idx);
    }

    void hideKeyboard() {
        if (searchInput == null) return;
        searchInput.clearFocus();
        InputMethodManager imm = m.getSystemService(InputMethodManager.class);
        if (imm != null) imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
    }
}
