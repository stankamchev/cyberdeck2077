import os
import math
import subprocess
import numpy as np
import struct
import zlib
import xml.etree.ElementTree as ET

ROOT_DIR = os.path.dirname(os.path.abspath(__file__))
OUT_RES = os.path.join(ROOT_DIR, 'res')
ICON_DIR = os.path.join(OUT_RES, 'drawable-nodpi')
XML_DIR = os.path.join(OUT_RES, 'xml')
os.makedirs(ICON_DIR, exist_ok=True)
os.makedirs(XML_DIR, exist_ok=True)

FONT_BOLD = os.path.join(ROOT_DIR, 'assets', 'fonts', 'ChakraPetch-Bold.ttf')
FONT_RAJ = os.path.join(ROOT_DIR, 'assets', 'fonts', 'Rajdhani-Bold.ttf')

# Palette
BG_MAIN = '#080a10'
BG_DEEP = '#040509'
PANEL   = '#111521'
CONTROL = '#293044'
TEXT    = '#f5f0d0'
MUTED   = '#9b987f'
YELLOW  = '#f2e600'
CYAN    = '#00e5ff'
MAGENTA = '#ff3ea5'
RED     = '#ff2d55'
GREEN   = '#91db70'
AMBER   = '#ffb000'

# Map every installed component -> (drawable_name, short_label/glyph_type, accent_color, corner_tag)
# Glyph types drawn cleanly in SVG -> PNG via ImageMagick!
APPS = [
    # Core / Dock / Comms
    ('com.google.android.dialer/.extensions.GoogleDialtactsActivity', 'ic_cp_phone', 'phone', YELLOW, '01'),
    ('com.google.android.apps.messaging/.ui.ConversationListActivity', 'ic_cp_sms', 'chat', YELLOW, '02'),
    ('com.google.android.contacts/com.android.contacts.activities.PeopleActivity', 'ic_cp_contacts', 'person', YELLOW, '03'),
    ('com.nothing.camera/.activity.CameraActivity', 'ic_cp_camera', 'camera', YELLOW, '04'),
    ('com.android.settings/.Settings', 'ic_cp_settings', 'gear', YELLOW, 'SYS'),
    ('com.android.chrome/com.google.android.apps.chrome.Main', 'ic_cp_chrome', 'globe', CYAN, 'NET'),
    ('com.brave.browser/com.google.android.apps.chrome.Main', 'ic_cp_brave', 'shield', YELLOW, 'BRV'),
    ('com.opera.gx/.MainActivity', 'ic_cp_operagx', 'ring', RED, 'GX'),

    # Social
    ('com.viber.voip/.WelcomeActivity', 'ic_cp_viber', 'wave_phone', MAGENTA, 'VB'),
    ('com.instagram.android/.activity.MainTabActivity', 'ic_cp_instagram', 'insta', MAGENTA, 'IG'),
    ('com.twitter.android/com.x.android.main.MainActivity', 'ic_cp_x', 'x_logo', TEXT, 'X'),
    ('com.facebook.aura/.main.AuraMainActivity', 'ic_cp_facebook', 'fb', CYAN, 'FB'),
    ('com.google.android.gm/.ConversationListActivityGmail', 'ic_cp_gmail', 'mail', YELLOW, 'GM'),
    ('com.microsoft.office.outlook/.MainActivity', 'ic_cp_outlook', 'mail', CYAN, 'OL'),
    ('com.google.android.apps.tachyon/.MainActivity', 'ic_cp_meet', 'video', CYAN, 'MT'),

    # AI
    ('com.openai.chatgpt/.MainActivity', 'ic_cp_chatgpt', 'hex_ai', YELLOW, 'AI'),
    ('com.anthropic.claude/.mainactivity.MainActivity', 'ic_cp_claude', 'burst', AMBER, 'CL'),
    ('com.google.android.apps.bard/.shellapp.BardEntryPointActivity', 'ic_cp_gemini', 'spark', CYAN, 'GM'),
    ('ai.x.grok/.main.GrokActivity', 'ic_cp_grok', 'slash', TEXT, 'GK'),
    ('ai.perplexity.app.android/.ui.main.MainActivity', 'ic_cp_perplexity', 'node', CYAN, 'PX'),
    ('com.google.android.apps.labs.language.tailwind/.MainActivityDev', 'ic_cp_notebooklm', 'book', CYAN, 'NB'),

    # Media / Entertainment
    ('com.google.android.youtube/.app.honeycomb.Shell$HomeActivity', 'ic_cp_youtube', 'play', RED, 'YT'),
    ('com.google.android.apps.youtube.music/.activities.MusicActivity', 'ic_cp_ytmusic', 'music', MAGENTA, 'YM'),
    ('org.videolan.vlc/.StartActivity', 'ic_cp_vlc', 'cone', AMBER, 'VLC'),
    ('com.shazam.android/.activities.SplashActivity', 'ic_cp_shazam', 'bolt', CYAN, 'SHZ'),
    ('com.google.android.apps.photos/.home.HomeActivity', 'ic_cp_photos', 'pinwheel', YELLOW, 'PH'),
    ('com.nothing.gallery/.activity.EntryActivity', 'ic_cp_gallery', 'image', TEXT, 'GL'),
    ('com.nothing.soundrecorder/.MainActivity', 'ic_cp_recorder', 'mic', YELLOW, 'REC'),
    ('grit.storytel.app/.MainActivity', 'ic_cp_storytel', 'audio', AMBER, 'ST'),

    # Money & Shopping
    ('com.google.android.apps.walletnfcrel/com.google.commerce.tapandpay.android.wallet.WalletActivity', 'ic_cp_wallet', 'card', GREEN, 'PAY'),
    ('com.pluxeegroup.consumers.global/.MainActivity', 'ic_cp_pluxee', 'x_bold', GREEN, 'PLX'),
    ('bg.billa.app/digital.riag.appsolution.MainActivity', 'ic_cp_billa', 'bag', YELLOW, 'BL'),
    ('com.lidl.eci.lidlplus/es.lidlplus.i18n.StandardLauncher', 'ic_cp_lidl', 'bag', CYAN, 'LD'),
    ('de.aboutyou.mobile.app/.MainActivity', 'ic_cp_aboutyou', 'tag', MAGENTA, 'AY'),
    ('de.aboutyou.outlet.app/.MainActivity', 'ic_cp_aboutyou_out', 'tag', YELLOW, 'OUT'),
    ('pl.modivo.modivoapp/.MainActivity', 'ic_cp_modivo', 'tag', TEXT, 'MD'),

    # Tools / Productivity / Navigation
    ('md.obsidian/.MainActivity', 'ic_cp_obsidian', 'crystal', MAGENTA, 'OB'),
    ('com.azure.authenticator/.ui.LaunchActivity', 'ic_cp_auth', 'lock', CYAN, '2FA'),
    ('com.google.android.apps.maps/com.google.android.maps.MapsActivity', 'ic_cp_maps', 'pin', YELLOW, 'MAP'),
    ('com.waze/.FreeMapAppActivity', 'ic_cp_waze', 'route', CYAN, 'WZ'),
    ('com.google.android.apps.translate/.TranslateActivity', 'ic_cp_translate', 'lang', CYAN, 'TR'),
    ('com.google.android.apps.docs/.app.NewMainProxyActivity', 'ic_cp_docs', 'doc', CYAN, 'DOC'),
    ('com.google.android.apps.docs.editors.sheets/com.google.android.apps.docs.app.NewMainProxyActivity', 'ic_cp_sheets', 'grid', GREEN, 'XLS'),
    ('com.google.android.keep/.activities.BrowseActivity', 'ic_cp_keep', 'note', YELLOW, 'KP'),
    ('com.google.android.apps.nbu.files/.home.HomeActivity', 'ic_cp_files', 'folder', YELLOW, 'FS'),
    ('com.google.android.apps.subscriptions.red/.LauncherActivity', 'ic_cp_one', 'one', CYAN, 'G1'),
    ('com.android.vending/.AssetBrowserActivity', 'ic_cp_play', 'store', GREEN, 'APP'),
    ('com.android.calculator/com.android.calculator2.Calculator', 'ic_cp_calc', 'calc', YELLOW, 'CAL'),
    ('com.google.android.calendar/com.android.calendar.AllInOneActivity', 'ic_cp_calendar', 'cal_box', YELLOW, 'DAY'),
    ('com.google.android.deskclock/com.android.deskclock.DeskClock', 'ic_cp_clock', 'clock', YELLOW, 'CLK'),
    ('com.google.android.googlequicksearchbox/.SearchActivity', 'ic_cp_search', 'search', YELLOW, 'QRY'),
    ('com.google.android.apps.safetyhub/.LauncherActivity', 'ic_cp_safety', 'plus', RED, 'MED'),

    # Games
    ('com.valvesoftware.android.steam.community/.MainActivity', 'ic_cp_steam', 'steam', CYAN, 'STM'),
    ('com.google.android.play.games/com.google.android.gms.games.ui.destination.main.MainActivity', 'ic_cp_playgames', 'pad', GREEN, 'GMS'),

    # Nothing System Apps
    ('com.nothing.weather/.ui.main.MainActivity', 'ic_cp_weather', 'sun', YELLOW, 'WX'),
    ('com.nothing.glyph/.MainActivity', 'ic_cp_glyph', 'glyph', YELLOW, 'GLY'),
    ('com.nothing.ntessentialspace/.MainActivity', 'ic_cp_essential', 'chip', YELLOW, 'ES'),
    ('com.nothing.essentialapps/.MainActivity', 'ic_cp_essential_apps', 'chip', CYAN, 'EA'),
    ('com.nothing.smartcenter/.host.MainActivity', 'ic_cp_nothingx', 'buds', TEXT, 'NX'),
    ('com.appslab.nothing.widgetspro/.MainActivity', 'ic_cp_widgetspro', 'widget', YELLOW, 'WP'),
    ('com.jndapp.nothing.widgets.pack/.MainActivity', 'ic_cp_everythingw', 'widget', CYAN, 'EW'),
    ('com.android.stk/.StkMain', 'ic_cp_stk', 'sim', MUTED, 'SIM'),

    # Our own Cyberdeck 2077 companion app!
    ('io.stambeto.cyberdeck2077/.NightFmActivity', 'ic_cp_radio', 'radio', MAGENTA, 'FM'),
    ('io.stambeto.cyberdeck2077/.MainActivity', 'ic_cp_cyberdeck', 'cyberdeck', YELLOW, '2077'),
]

def glyph_svg(kind, color):
    # Centered inside 192x192 viewBox (safe zone ~56..136)
    s = f'stroke="{color}" stroke-width="7.5" stroke-linecap="square" stroke-linejoin="miter" fill="none"'
    sf = f'fill="{color}"'
    return {
        'phone': f'<path d="M68 62 L84 62 L90 80 L79 90 Q90 112 108 119 L118 108 L134 114 L134 130 Q106 140 80 116 Q58 92 68 62 Z" {s}/>',
        'chat': f'<path d="M58 66 H134 V116 H92 L70 132 V116 H58 Z" {s}/><line x1="74" y1="84" x2="118" y2="84" {s}/><line x1="74" y1="100" x2="104" y2="100" {s}/>',
        'person': f'<circle cx="96" cy="76" r="16" {s}/><path d="M64 130 L72 106 H120 L128 130" {s}/>',
        'camera': f'<path d="M58 76 H76 L83 64 H109 L116 76 H134 V126 H58 Z" {s}/><circle cx="96" cy="100" r="16" {s}/><circle cx="122" cy="86" r="3.5" {sf}/>',
        'gear': f'<circle cx="96" cy="96" r="16" {s}/><path d="M96 58 V70 M96 122 V134 M58 96 H70 M122 96 H134 M69 69 L78 78 M114 114 L123 123 M123 69 L114 78 M78 114 L69 123" {s}/><circle cx="96" cy="96" r="28" stroke="{color}" stroke-width="5" fill="none" stroke-dasharray="14 10"/>',
        'globe': f'<circle cx="96" cy="96" r="34" {s}/><ellipse cx="96" cy="96" rx="16" ry="34" stroke="{color}" stroke-width="5.5" fill="none"/><line x1="62" y1="96" x2="130" y2="96" stroke="{color}" stroke-width="5.5"/>',
        'shield': f'<path d="M96 60 L128 72 V98 C128 118 112 129 96 136 C80 129 64 118 64 98 V72 Z" {s}/><path d="M84 96 L94 106 L112 86" stroke="{color}" stroke-width="7" fill="none"/>',
        'ring': f'<ellipse cx="96" cy="96" rx="31" ry="35" {s}/><ellipse cx="101" cy="96" rx="18" ry="27" stroke="{YELLOW}" stroke-width="5.5" fill="none"/>',
        'wave_phone': f'<path d="M70 64 L84 64 L89 80 L79 88 Q90 108 106 116 L115 106 L130 112 L130 126 Q104 134 80 112 Q60 92 70 64 Z" {s}/><path d="M104 66 Q126 68 128 92" stroke="{CYAN}" stroke-width="5" fill="none"/>',
        'insta': f'<rect x="64" y="64" width="64" height="64" rx="12" {s}/><circle cx="96" cy="96" r="15" {s}/><circle cx="116" cy="76" r="4" {sf}/>',
        'x_logo': f'<path d="M66 64 L126 128 M126 64 L66 128" stroke="{color}" stroke-width="9" stroke-linecap="square"/><line x1="64" y1="64" x2="82" y2="64" stroke="{YELLOW}" stroke-width="5"/>',
        'fb': f'<path d="M110 64 H98 C86 64 82 72 82 84 V130 M68 96 H110" {s}/>',
        'mail': f'<rect x="60" y="70" width="72" height="52" {s}/><path d="M60 72 L96 102 L132 72" {s}/>',
        'video': f'<rect x="58" y="72" width="54" height="48" {s}/><path d="M112 86 L134 74 V118 L112 106 Z" {s}/>',
        'hex_ai': f'<polygon points="96,58 129,77 129,115 96,134 63,115 63,77" {s}/><polygon points="96,76 113,86 113,106 96,116 79,106 79,86" stroke="{CYAN}" stroke-width="4.5" fill="none"/><circle cx="96" cy="96" r="5" {sf}/>',
        'burst': f'<path d="M96 58 V134 M58 96 H134 M69 69 L123 123 M123 69 L69 123" stroke="{color}" stroke-width="7.5" stroke-linecap="square"/><circle cx="96" cy="96" r="8" fill="{BG_MAIN}" stroke="{YELLOW}" stroke-width="4"/>',
        'spark': f'<path d="M96 56 L106 86 L136 96 L106 106 L96 136 L86 106 L56 96 L86 86 Z" {s}/>',
        'slash': f'<circle cx="96" cy="96" r="29" {s}/><line x1="66" y1="128" x2="128" y2="62" stroke="{YELLOW}" stroke-width="8"/>',
        'node': f'<circle cx="96" cy="96" r="10" {sf}/><path d="M96 60 V82 M96 110 V132 M60 96 H82 M110 96 H132 M70 70 L84 84 M108 108 L122 122" stroke="{color}" stroke-width="6"/><rect x="86" y="56" width="20" height="8" {sf}/>',
        'book': f'<path d="M64 62 H126 V130 H64 Z M78 62 V130" {s}/><line x1="90" y1="84" x2="114" y2="84" stroke="{YELLOW}" stroke-width="5"/><line x1="90" y1="100" x2="110" y2="100" stroke="{color}" stroke-width="4.5"/>',
        'play': f'<rect x="58" y="70" width="76" height="52" {s}/><polygon points="88,84 88,108 112,96" {sf}/>',
        'music': f'<circle cx="96" cy="96" r="32" {s}/><polygon points="89,81 89,111 114,96" {sf}/>',
        'cone': f'<polygon points="96,58 128,128 64,128" {s}/><line x1="78" y1="98" x2="114" y2="98" stroke="{YELLOW}" stroke-width="6"/><line x1="86" y1="80" x2="106" y2="80" stroke="{color}" stroke-width="5"/>',
        'bolt': f'<polygon points="104,56 68,100 94,100 84,136 124,90 98,90" {s}/>',
        'pinwheel': f'<polygon points="96,60 112,80 96,96 80,80" {s}/><polygon points="132,96 112,112 96,96 112,80" stroke="{CYAN}" stroke-width="5.5" fill="none"/><polygon points="96,132 80,112 96,96 112,112" stroke="{MAGENTA}" stroke-width="5.5" fill="none"/><polygon points="60,96 80,80 96,96 80,112" stroke="{GREEN}" stroke-width="5.5" fill="none"/>',
        'image': f'<rect x="60" y="66" width="72" height="60" {s}/><polyline points="62,114 84,92 102,110 116,96 130,114" stroke="{YELLOW}" stroke-width="5.5" fill="none"/><circle cx="114" cy="82" r="5" {sf}/>',
        'mic': f'<rect x="82" y="58" width="28" height="44" rx="14" {s}/><path d="M68 94 C68 114 124 114 124 94 M96 116 V134 M80 134 H112" {s}/>',
        'audio': f'<path d="M62 106 V88 M78 118 V74 M96 130 V62 M114 114 V78 M130 104 V90" stroke="{color}" stroke-width="7.5"/>',
        'card': f'<rect x="58" y="68" width="76" height="54" {s}/><line x1="58" y1="86" x2="134" y2="86" stroke="{YELLOW}" stroke-width="7"/><rect x="70" y="102" width="18" height="8" {sf}/>',
        'x_bold': f'<path d="M68 68 L124 124 M124 68 L68 124" stroke="{color}" stroke-width="11"/>',
        'bag': f'<path d="M66 78 H126 L132 130 H60 Z" {s}/><path d="M80 78 V68 C80 58 112 58 112 68 V78" {s}/>',
        'tag': f'<path d="M62 64 H98 L134 100 L100 134 L62 98 Z" {s}/><circle cx="82" cy="84" r="5.5" {sf}/>',
        'crystal': f'<polygon points="96,56 122,84 112,132 82,134 68,94" {s}/><polyline points="96,56 90,98 112,132" stroke="{CYAN}" stroke-width="4.5" fill="none"/><polyline points="68,94 90,98 122,84" stroke="{YELLOW}" stroke-width="4" fill="none"/>',
        'lock': f'<rect x="68" y="90" width="56" height="42" {s}/><path d="M80 90 V74 C80 60 112 60 112 74 V90" {s}/><circle cx="96" cy="111" r="5.5" fill="{YELLOW}"/>',
        'pin': f'<path d="M96 58 C78 58 68 72 68 88 C68 112 96 136 96 136 C96 136 124 112 124 88 C124 72 114 58 96 58 Z" {s}/><circle cx="96" cy="88" r="10" fill="{CYAN}"/>',
        'route': f'<circle cx="72" cy="122" r="10" {s}/><circle cx="120" cy="70" r="10" stroke="{YELLOW}" stroke-width="6.5" fill="none"/><path d="M80 116 L104 94 L92 84 L112 74" {s}/>',
        'lang': f'<path d="M60 72 H108 M84 62 V72 M68 72 Q80 104 104 116 M96 72 Q84 104 64 116" stroke="{color}" stroke-width="6" fill="none"/><path d="M104 128 L118 86 L132 128 M109 114 H127" stroke="{YELLOW}" stroke-width="5.5" fill="none"/>',
        'doc': f'<path d="M68 58 H110 L126 74 V134 H68 Z" {s}/><line x1="80" y1="90" x2="114" y2="90" stroke="{color}" stroke-width="5"/><line x1="80" y1="106" x2="114" y2="106" stroke="{color}" stroke-width="5"/><line x1="80" y1="120" x2="100" y2="120" stroke="{YELLOW}" stroke-width="5"/>',
        'grid': f'<rect x="64" y="64" width="64" height="64" {s}/><line x1="64" y1="86" x2="128" y2="86" {s}/><line x1="64" y1="108" x2="128" y2="108" {s}/><line x1="94" y1="64" x2="94" y2="128" {s}/>',
        'note': f'<path d="M66 62 H126 V112 L106 132 H66 Z" {s}/><line x1="80" y1="86" x2="112" y2="86" stroke="{color}" stroke-width="5"/><line x1="80" y1="102" x2="102" y2="102" stroke="{color}" stroke-width="5"/>',
        'folder': f'<path d="M58 72 H88 L98 84 H134 V128 H58 Z" {s}/>',
        'one': f'<polyline points="78,78 98,62 98,132" stroke="{color}" stroke-width="11" fill="none"/><line x1="78" y1="132" x2="118" y2="132" stroke="{YELLOW}" stroke-width="7"/>',
        'store': f'<polygon points="70,60 132,96 70,132" {s}/><line x1="72" y1="64" x2="108" y2="110" stroke="{CYAN}" stroke-width="5"/>',
        'calc': f'<rect x="64" y="60" width="64" height="72" {s}/><rect x="74" y="70" width="44" height="16" fill="{YELLOW}"/><circle cx="80" cy="102" r="4" {sf}/><circle cx="96" cy="102" r="4" {sf}/><circle cx="112" cy="102" r="4" {sf}/><circle cx="80" cy="118" r="4" {sf}/><circle cx="96" cy="118" r="4" {sf}/><circle cx="112" cy="118" r="4" fill="{CYAN}"/>',
        'cal_box': f'<rect x="62" y="68" width="68" height="62" {s}/><line x1="62" y1="88" x2="130" y2="88" stroke="{YELLOW}" stroke-width="6"/><line x1="80" y1="58" x2="80" y2="74" {s}/><line x1="112" y1="58" x2="112" y2="74" {s}/><rect x="78" y="100" width="18" height="16" fill="{YELLOW}"/>',
        'clock': f'<circle cx="96" cy="96" r="34" {s}/><polyline points="96,74 96,96 114,108" stroke="{YELLOW}" stroke-width="7" fill="none"/>',
        'search': f'<circle cx="90" cy="90" r="24" {s}/><line x1="108" y1="108" x2="132" y2="132" stroke="{YELLOW}" stroke-width="9"/>',
        'plus': f'<path d="M96 62 V130 M62 96 H130" stroke="{color}" stroke-width="11"/>',
        'steam': f'<circle cx="116" cy="78" r="14" {s}/><circle cx="76" cy="116" r="12" {s}/><line x1="84" y1="108" x2="106" y2="88" stroke="{YELLOW}" stroke-width="9"/>',
        'pad': f'<polygon points="62,84 82,70 110,70 130,84 128,122 108,122 96,108 84,122 64,122" {s}/><circle cx="80" cy="94" r="4.5" fill="{YELLOW}"/><circle cx="112" cy="94" r="4.5" fill="{CYAN}"/>',
        'sun': f'<circle cx="96" cy="96" r="16" {s}/><path d="M96 58 V68 M96 124 V134 M58 96 H68 M124 96 H134 M69 69 L76 76 M116 116 L123 123 M123 69 L116 76 M76 116 L69 123" stroke="{YELLOW}" stroke-width="6"/>',
        'glyph': f'<circle cx="96" cy="96" r="28" stroke="{color}" stroke-width="5" stroke-dasharray="18 8" fill="none"/><circle cx="96" cy="96" r="8" fill="{YELLOW}"/><circle cx="96" cy="134" r="4" fill="{RED}"/>',
        'chip': f'<rect x="74" y="74" width="44" height="44" {s}/><path d="M84 58 V74 M108 58 V74 M84 118 V134 M108 118 V134 M58 84 H74 M58 108 H74 M118 84 H134 M118 108 H134" stroke="{color}" stroke-width="5"/>',
        'buds': f'<circle cx="78" cy="88" r="13" {s}/><rect x="74" y="100" width="8" height="28" {sf}/><circle cx="114" cy="88" r="13" {s}/><rect x="110" y="100" width="8" height="28" {sf}/>',
        'widget': f'<rect x="62" y="62" width="32" height="32" {s}/><rect x="102" y="62" width="28" height="32" stroke="{CYAN}" stroke-width="5.5" fill="none"/><rect x="62" y="102" width="68" height="28" stroke="{YELLOW}" stroke-width="5.5" fill="none"/>',
        'radio': f'<rect x="62" y="82" width="68" height="50" rx="4" {s}/><line x1="76" y1="70" x2="106" y2="60" stroke="{CYAN}" stroke-width="5"/><circle cx="82" cy="107" r="11" stroke="{YELLOW}" stroke-width="5.5" fill="none"/><line x1="82" y1="107" x2="88" y2="101" stroke="{YELLOW}" stroke-width="4.5"/><path d="M108 98 H120 M108 110 H120" stroke="{color}" stroke-width="5"/><path d="M116 64 Q130 72 132 84 M106 68 Q116 73 118 84" stroke="{CYAN}" stroke-width="4.5" fill="none"/>',
        'sim': f'<path d="M68 60 H108 L124 76 V132 H68 Z" {s}/><rect x="80" y="92" width="32" height="26" stroke="{YELLOW}" stroke-width="4.5" fill="none"/>',
        'cyberdeck': f'<polygon points="96,52 136,74 136,118 96,140 56,118 56,74" stroke="{YELLOW}" stroke-width="7.5" fill="#111521"/><polygon points="96,70 118,82 118,110 96,122 74,110 74,82" stroke="{CYAN}" stroke-width="4.5" fill="none"/><path d="M86 96 L96 86 L106 96 L96 106 Z" fill="{RED}"/>',
    }[kind]

def make_icon_svg(glyph, accent, tag, is_app_launcher=False):
    g_code = glyph_svg(glyph, accent)
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="192" height="192" viewBox="0 0 192 192">
  <defs>
    <linearGradient id="cpGrad" x1="0%" y1="0%" x2="100%" y2="100%">
      <stop offset="0%" stop-color="{RED}"/>
      <stop offset="52%" stop-color="{accent}"/>
      <stop offset="100%" stop-color="{YELLOW}"/>
    </linearGradient>
    <linearGradient id="bgGrad" x1="0%" y1="0%" x2="0%" y2="100%">
      <stop offset="0%" stop-color="#131826"/>
      <stop offset="100%" stop-color="#05070c"/>
    </linearGradient>
    <pattern id="scan" width="4" height="4" patternUnits="userSpaceOnUse">
      <rect width="4" height="1" fill="#ffffff" fill-opacity="0.035"/>
    </pattern>
  </defs>
  <!-- Chamfered dark Cyberpunk 2077 plate -->
  <polygon points="34,12 158,12 180,34 180,158 158,180 34,180 12,158 12,34" fill="url(#bgGrad)" stroke="url(#cpGrad)" stroke-width="5.5"/>
  <!-- Subtle scanline texture -->
  <polygon points="34,12 158,12 180,34 180,158 158,180 34,180 12,158 12,34" fill="url(#scan)"/>
  <!-- Inner faint control rim -->
  <polygon points="40,22 152,22 170,40 170,152 152,170 40,170 22,152 22,40" fill="none" stroke="{CONTROL}" stroke-width="2" stroke-opacity="0.8"/>
  <!-- Top corner cyber notch bar -->
  <rect x="44" y="21" width="44" height="5" fill="{YELLOW}" fill-opacity="0.9"/>
  <rect x="132" y="166" width="20" height="5" fill="{accent}" fill-opacity="0.9"/>
  <!-- Main crisp glyph -->
  <g transform="translate(0,-2)">
    {g_code}
  </g>
  <!-- Micro sector label -->
  <text x="96" y="158" text-anchor="middle" font-family="Chakra Petch, Rajdhani, Liberation Sans, sans-serif" font-weight="bold" font-size="16" fill="{MUTED}" letter-spacing="2">{tag}</text>
</svg>'''

def render_svg(svg_str, out_png):
    tmp_svg = out_png + '.svg'
    with open(tmp_svg, 'w') as f:
        f.write(svg_str)
    subprocess.run(['magick', '-background', 'none', tmp_svg, '-resize', '192x192', out_png], check=True)
    os.remove(tmp_svg)

def main():
    appfilter = ['<?xml version="1.0" encoding="utf-8"?>', '<resources>',
                 '    <iconback img1="ic_cp_back" />',
                 '    <iconmask img1="ic_cp_mask" />',
                 '    <iconupon img1="ic_cp_upon" />',
                 '    <scale factor="0.72" />']
    drawable_xml = ['<?xml version="1.0" encoding="utf-8"?>', '<resources>',
                    '    <version>1</version>',
                    '    <category title="Cyberdeck 2077" />']

    # Back / Mask / Upon fallback for unthemed future apps
    back_svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="192" height="192" viewBox="0 0 192 192">
      <defs><linearGradient id="g" x1="0%" y1="0%" x2="100%" y2="100%"><stop offset="0%" stop-color="{RED}"/><stop offset="100%" stop-color="{YELLOW}"/></linearGradient></defs>
      <polygon points="34,12 158,12 180,34 180,158 158,180 34,180 12,158 12,34" fill="{BG_MAIN}" stroke="url(#g)" stroke-width="6"/>
    </svg>'''
    mask_svg = '''<svg xmlns="http://www.w3.org/2000/svg" width="192" height="192" viewBox="0 0 192 192">
      <polygon points="36,16 156,16 176,36 176,156 156,176 36,176 16,156 16,36" fill="#000000"/>
    </svg>'''
    upon_svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="192" height="192" viewBox="0 0 192 192">
      <rect x="44" y="20" width="44" height="5" fill="{YELLOW}" fill-opacity="0.85"/>
    </svg>'''
    render_svg(back_svg, os.path.join(ICON_DIR, 'ic_cp_back.png'))
    render_svg(mask_svg, os.path.join(ICON_DIR, 'ic_cp_mask.png'))
    render_svg(upon_svg, os.path.join(ICON_DIR, 'ic_cp_upon.png'))

    seen_drawables = set()
    for comp, dname, glyph, accent, tag in APPS:
        png_path = os.path.join(ICON_DIR, f'{dname}.png')
        if dname not in seen_drawables:
            render_svg(make_icon_svg(glyph, accent, tag), png_path)
            drawable_xml.append(f'    <item drawable="{dname}" />')
            seen_drawables.add(dname)
        appfilter.append(f'    <item component="ComponentInfo{{{comp}}}" drawable="{dname}" />')

    appfilter.append('</resources>')
    drawable_xml.append('</resources>')
    with open(os.path.join(XML_DIR, 'appfilter.xml'), 'w') as f:
        f.write('\n'.join(appfilter) + '\n')
    with open(os.path.join(XML_DIR, 'drawable.xml'), 'w') as f:
        f.write('\n'.join(drawable_xml) + '\n')
    # Mirror in assets/ for launchers that read assets/appfilter.xml!
    assets_dir = os.path.join(ROOT_DIR, 'assets')
    os.makedirs(assets_dir, exist_ok=True)
    with open(os.path.join(assets_dir, 'appfilter.xml'), 'w') as f:
        f.write('\n'.join(appfilter) + '\n')
    print(f'Generated {len(seen_drawables)} Cyberpunk 2077 icons + appfilter.xml')

if __name__ == '__main__':
    main()
