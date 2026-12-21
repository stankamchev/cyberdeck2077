#!/usr/bin/env python3
"""Generates 15 bespoke Cyberpunk 2077 radio station emblem artworks (256x256 PNG)."""
import os
import subprocess
import tempfile

ROOT = os.path.dirname(os.path.abspath(__file__))
OUT_DIR = os.path.join(ROOT, "res", "drawable-nodpi")
FONT_DIR = os.path.join(ROOT, "assets", "fonts")


def wrap_svg(bg_top, bg_bot, accent1, accent2, freq, title_top, title_bot, emblem_svg):
    top_size = 21 if len(title_top) >= 12 else 25
    bot_size = 15 if len(title_bot) >= 15 else 17
    title_block = (
        f'<text x="128" y="213" text-anchor="middle" font-family="Chakra Petch, sans-serif" '
        f'font-weight="700" font-size="{top_size}" letter-spacing="1.2" fill="#F5F0D0">{title_top}</text>'
        f'<text x="128" y="235" text-anchor="middle" font-family="Chakra Petch, sans-serif" '
        f'font-weight="700" font-size="{bot_size}" letter-spacing="1.8" fill="{accent1}">{title_bot}</text>'
        if title_bot
        else f'<text x="128" y="226" text-anchor="middle" font-family="Chakra Petch, sans-serif" '
             f'font-weight="700" font-size="{top_size}" letter-spacing="1.4" fill="#F5F0D0">{title_top}</text>'
    )
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="256" height="256" viewBox="0 0 256 256">
  <defs>
    <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0%" stop-color="{bg_top}"/>
      <stop offset="100%" stop-color="{bg_bot}"/>
    </linearGradient>
    <linearGradient id="frame" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0%" stop-color="{accent1}"/>
      <stop offset="100%" stop-color="{accent2}"/>
    </linearGradient>
    <radialGradient id="glow" cx="50%" cy="44%" r="48%">
      <stop offset="0%" stop-color="{accent1}" stop-opacity="0.34"/>
      <stop offset="55%" stop-color="{accent2}" stop-opacity="0.12"/>
      <stop offset="100%" stop-color="{bg_bot}" stop-opacity="0"/>
    </radialGradient>
    <pattern id="scan" width="4" height="5" patternUnits="userSpaceOnUse">
      <rect width="4" height="1.2" fill="#FFFFFF" fill-opacity="0.045"/>
    </pattern>
    <filter id="neon" x="-25%" y="-25%" width="150%" height="150%">
      <feGaussianBlur stdDeviation="3.2" result="b"/>
      <feMerge><feMergeNode in="b"/><feMergeNode in="SourceGraphic"/></feMerge>
    </filter>
  </defs>
  <rect width="256" height="256" fill="url(#bg)"/>
  <rect width="256" height="256" fill="url(#glow)"/>
  <rect width="256" height="256" fill="url(#scan)"/>

  <!-- Subtle diagonal cyber lines -->
  <g stroke="{accent1}" stroke-opacity="0.09" stroke-width="1">
    <line x1="0" y1="64" x2="64" y2="0"/>
    <line x1="192" y1="256" x2="256" y2="192"/>
    <line x1="0" y1="184" x2="256" y2="184" stroke-opacity="0.22"/>
  </g>

  <!-- Corner HUD brackets -->
  <path d="M10 34 L10 10 L34 10 M222 10 L246 10 L246 34 M10 222 L10 246 L34 246 M222 246 L246 246 L246 222"
        fill="none" stroke="url(#frame)" stroke-width="2.5" opacity="0.85"/>

  <!-- Frequency badge top-left -->
  <rect x="16" y="16" width="88" height="24" rx="2" fill="#05070D" fill-opacity="0.82" stroke="{accent1}" stroke-width="1.2"/>
  <text x="60" y="33" text-anchor="middle" font-family="Electrolize, monospace" font-weight="700" font-size="14" letter-spacing="1" fill="{accent1}">{freq}</text>
  <circle cx="233" cy="28" r="4" fill="{accent2}" filter="url(#neon)"/>

  <!-- Main bespoke emblem -->
  <g filter="url(#neon)">
    {emblem_svg}
  </g>

  <!-- Bottom title plate -->
  <rect x="10" y="186" width="236" height="58" fill="#05070D" fill-opacity="0.72"/>
  <rect x="10" y="186" width="236" height="2" fill="url(#frame)"/>
  {title_block}
</svg>'''


STATIONS = [
    # 1. 88.9 Pacific Dreams — Neon palm trees over synthwave sunset & calm ocean grid
    ("radio_pacific_dreams", "#131936", "#070912", "#00E5FF", "#FF3EA5", "88.9 FM", "PACIFIC", "DREAMS", '''
      <defs>
        <linearGradient id="sun" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stop-color="#FFE600"/>
          <stop offset="52%" stop-color="#FF3EA5"/>
          <stop offset="100%" stop-color="#7B2CFF"/>
        </linearGradient>
      </defs>
      <circle cx="128" cy="112" r="46" fill="url(#sun)"/>
      <g fill="#0A0E22">
        <rect x="78" y="114" width="100" height="4"/>
        <rect x="78" y="124" width="100" height="5"/>
        <rect x="78" y="135" width="100" height="6"/>
        <rect x="78" y="147" width="100" height="8"/>
      </g>
      <path d="M52 158 L204 158 M68 168 L188 168 M92 158 L76 176 M128 158 L128 176 M164 158 L180 176"
            stroke="#00E5FF" stroke-width="2" fill="none" opacity="0.9"/>
      <!-- Palm silhouette -->
      <path d="M104 158 Q112 126 106 96" stroke="#070912" stroke-width="6" fill="none" stroke-linecap="round"/>
      <path d="M106 96 Q84 82 68 94 Q88 92 106 100 M106 96 Q90 74 78 68 Q94 78 106 96
               M106 96 Q128 76 146 86 Q126 88 106 100 M106 96 Q130 92 142 108 Q124 102 106 100"
            fill="#070912" stroke="#00E5FF" stroke-width="1.2"/>
    '''),

    # 2. 89.3 Radio Vexelstrom — Aggressive jagged crimson/yellow industrial lightning bolt & gear
    ("radio_vexelstrom", "#210B14", "#08070B", "#FF2D55", "#F2E600", "89.3 FM", "RADIO", "VEXELSTROM", '''
      <polygon points="128,54 186,86 186,144 128,174 70,144 70,86"
               fill="#15070D" stroke="#FF2D55" stroke-width="3.5"/>
      <polygon points="140,62 96,120 126,120 112,168 164,104 132,104"
               fill="#F2E600" stroke="#FF2D55" stroke-width="2"/>
      <line x1="50" y1="92" x2="72" y2="92" stroke="#F2E600" stroke-width="3"/>
      <line x1="184" y1="138" x2="206" y2="138" stroke="#F2E600" stroke-width="3"/>
    '''),

    # 3. 89.7 Growl FM — Fierce neon-yellow & cyan cyber-wolf/hound head with soundwaves
    ("radio_growl_fm", "#181B0B", "#07090F", "#F2E600", "#00E5FF", "89.7 FM", "GROWL FM", "DJ ASH // 2.0", '''
      <!-- Soundwave arcs -->
      <path d="M62 84 A56 56 0 0 0 62 144 M46 72 A72 72 0 0 0 46 156" fill="none" stroke="#00E5FF" stroke-width="3.5" stroke-linecap="round"/>
      <path d="M194 84 A56 56 0 0 1 194 144 M210 72 A72 72 0 0 1 210 156" fill="none" stroke="#00E5FF" stroke-width="3.5" stroke-linecap="round"/>
      <!-- Angular geometric wolf emblem -->
      <polygon points="90,62 110,84 146,84 166,62 174,106 154,158 128,172 102,158 82,106"
               fill="#111521" stroke="#F2E600" stroke-width="3.5"/>
      <polygon points="98,104 118,112 104,120" fill="#00E5FF"/>
      <polygon points="158,104 138,112 152,120" fill="#00E5FF"/>
      <polygon points="116,134 140,134 128,150" fill="#F2E600"/>
      <path d="M108 152 L116 144 L122 154 L128 144 L134 154 L140 144 L148 152"
            fill="none" stroke="#FF3EA5" stroke-width="2.5"/>
    '''),

    # 4. 91.9 Royal Blue Radio — Nocturnal cobalt blue & gold art-deco crown + saxophone
    ("radio_royal_blue", "#0A1738", "#050814", "#38A3FF", "#FFD166", "91.9 FM", "ROYAL BLUE", "JAZZ RADIO", '''
      <circle cx="128" cy="116" r="56" fill="#071029" stroke="#38A3FF" stroke-width="2.5"/>
      <!-- Art-deco crown -->
      <polygon points="94,82 102,60 116,74 128,54 140,74 154,60 162,82"
               fill="#FFD166" stroke="#38A3FF" stroke-width="1.5"/>
      <!-- Stylized saxophone silhouette -->
      <path d="M114 92 L124 92 L134 136 Q137 148 148 142 Q156 138 154 126 L166 120 L168 134 Q166 158 144 160 Q122 162 118 140 L110 98 Z"
            fill="#38A3FF" stroke="#FFD166" stroke-width="2"/>
      <circle cx="122" cy="110" r="2.5" fill="#FFD166"/>
      <circle cx="125" cy="122" r="2.5" fill="#FFD166"/>
      <circle cx="128" cy="134" r="2.5" fill="#FFD166"/>
    '''),

    # 5. 92.9 Night FM — Electric yellow & cyan Night City skyline + radio waves
    ("radio_night_fm", "#0B162C", "#05070E", "#00E5FF", "#F2E600", "92.9 FM", "NIGHT FM", "ELECTRONIC", '''
      <!-- Signal arcs -->
      <path d="M98 76 A38 38 0 0 1 158 76" fill="none" stroke="#00E5FF" stroke-width="3"/>
      <path d="M84 64 A54 54 0 0 1 172 64" fill="none" stroke="#FF3EA5" stroke-width="2.5" opacity="0.85"/>
      <line x1="128" y1="62" x2="128" y2="96" stroke="#F2E600" stroke-width="3"/>
      <circle cx="128" cy="62" r="4.5" fill="#F2E600"/>
      <!-- Skyline towers -->
      <rect x="64" y="114" width="20" height="58" fill="#132240" stroke="#00E5FF" stroke-width="2"/>
      <rect x="88" y="96" width="24" height="76" fill="#182C52" stroke="#F2E600" stroke-width="2"/>
      <rect x="116" y="84" width="24" height="88" fill="#1A2442" stroke="#00E5FF" stroke-width="2.5"/>
      <rect x="144" y="102" width="22" height="70" fill="#182C52" stroke="#FF3EA5" stroke-width="2"/>
      <rect x="170" y="122" width="22" height="50" fill="#132240" stroke="#00E5FF" stroke-width="2"/>
      <g fill="#F2E600">
        <rect x="94" y="106" width="12" height="4"/><rect x="94" y="118" width="12" height="4"/>
        <rect x="122" y="94" width="12" height="4"/><rect x="122" y="108" width="12" height="4"/><rect x="122" y="122" width="12" height="4"/>
        <rect x="150" y="114" width="10" height="4"/>
      </g>
    '''),

    # 6. 95.2 Samizdat Radio — Underground stencil cassette reel + broadcast eye
    ("radio_samizdat", "#171426", "#06070D", "#FF3EA5", "#00E5FF", "95.2 FM", "SAMIZDAT", "CLUB // BEATS", '''
      <!-- Brutalist cassette body -->
      <rect x="54" y="76" width="148" height="88" rx="6" fill="#10131F" stroke="#00E5FF" stroke-width="3"/>
      <rect x="68" y="88" width="120" height="46" rx="3" fill="#060810" stroke="#FF3EA5" stroke-width="2"/>
      <!-- Reels -->
      <circle cx="98" cy="111" r="15" fill="none" stroke="#00E5FF" stroke-width="3"/>
      <circle cx="98" cy="111" r="5" fill="#FF3EA5"/>
      <circle cx="158" cy="111" r="15" fill="none" stroke="#00E5FF" stroke-width="3"/>
      <circle cx="158" cy="111" r="5" fill="#FF3EA5"/>
      <line x1="113" y1="111" x2="143" y2="111" stroke="#F2E600" stroke-width="2.5" stroke-dasharray="4 3"/>
      <!-- Bottom cassette trapezoid -->
      <polygon points="84,164 94,144 162,144 172,164" fill="#191F33" stroke="#00E5FF" stroke-width="2"/>
    '''),

    # 7. 96.1 Ritual FM — Brutal heavy metal crimson sigil & horned cyber skull
    ("radio_ritual_fm", "#26080E", "#060407", "#FF2D55", "#F5F0D0", "96.1 FM", "RITUAL FM", "HEAVY METAL", '''
      <!-- Sharp pentagram ring -->
      <circle cx="128" cy="115" r="56" fill="#100407" stroke="#FF2D55" stroke-width="3"/>
      <polygon points="128,168 94,74 176,132 80,132 162,74" fill="none" stroke="#FF2D55" stroke-width="2.5" opacity="0.8"/>
      <!-- Geometric skull -->
      <polygon points="104,88 128,76 152,88 156,120 142,136 142,150 114,150 114,136 100,120"
               fill="#F5F0D0" stroke="#FF2D55" stroke-width="2"/>
      <polygon points="110,108 122,114 112,120" fill="#0A0406"/>
      <polygon points="146,108 134,114 144,120" fill="#0A0406"/>
      <polygon points="124,128 132,128 128,120" fill="#0A0406"/>
      <line x1="120" y1="138" x2="120" y2="150" stroke="#0A0406" stroke-width="2.5"/>
      <line x1="128" y1="138" x2="128" y2="150" stroke="#0A0406" stroke-width="2.5"/>
      <line x1="136" y1="138" x2="136" y2="150" stroke="#0A0406" stroke-width="2.5"/>
    '''),

    # 8. 98.7 Body Heat Radio — Glossy neon hot-pink chrome heart with sparkles
    ("radio_body_heat", "#2C0A24", "#09050E", "#FF3EA5", "#00E5FF", "98.7 FM", "BODY HEAT", "NEON POP", '''
      <defs>
        <linearGradient id="heartg" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0%" stop-color="#FF7AD9"/>
          <stop offset="50%" stop-color="#FF2E93"/>
          <stop offset="100%" stop-color="#9A1CFF"/>
        </linearGradient>
      </defs>
      <!-- Neon heart -->
      <path d="M128 166 C128 166 72 132 72 96 C72 74 90 62 108 66 C118 68 124 75 128 83 C132 75 138 68 148 66 C166 62 184 74 184 96 C184 132 128 166 128 166 Z"
            fill="url(#heartg)" stroke="#00E5FF" stroke-width="3"/>
      <!-- Pulse line inside heart -->
      <polyline points="80,110 104,110 114,90 126,132 138,100 148,110 176,110"
                fill="none" stroke="#F5F0D0" stroke-width="3.5" stroke-linejoin="round"/>
      <!-- Cyber star sparkles -->
      <path d="M62 66 L66 74 L74 78 L66 82 L62 90 L58 82 L50 78 L58 74 Z" fill="#F2E600"/>
      <path d="M194 64 L197 70 L203 73 L197 76 L194 82 L191 76 L185 73 L191 70 Z" fill="#00E5FF"/>
    '''),

    # 9. 99.9 Impulse — Hypnotic DJ turntable & concentric turquoise/violet sound rings
    ("radio_impulse", "#0D1C2B", "#070612", "#00E5FF", "#B44CFF", "99.9 FM", "IMPULSE", "IDRIS ELBA // 2.0", '''
      <circle cx="128" cy="115" r="58" fill="#080B18" stroke="#B44CFF" stroke-width="3"/>
      <circle cx="128" cy="115" r="44" fill="none" stroke="#00E5FF" stroke-width="2.5" stroke-dasharray="18 8"/>
      <circle cx="128" cy="115" r="30" fill="none" stroke="#FF3EA5" stroke-width="2.5" stroke-dasharray="12 6"/>
      <circle cx="128" cy="115" r="14" fill="#00E5FF"/>
      <circle cx="128" cy="115" r="5" fill="#080B18"/>
      <!-- DJ tonearm -->
      <path d="M188 72 L166 128 L154 134" fill="none" stroke="#F2E600" stroke-width="4" stroke-linecap="round"/>
      <circle cx="188" cy="72" r="7" fill="#F2E600"/>
    '''),

    # 10. 101.9 The Dirge — Street-art golden crown & underground boombox speaker
    ("radio_the_dirge", "#231A09", "#08070B", "#F2E600", "#FF2D55", "101.9 FM", "THE DIRGE", "HIP-HOP // RAP", '''
      <!-- Street crown -->
      <polygon points="82,92 92,60 112,78 128,54 144,78 164,60 174,92"
               fill="#F2E600" stroke="#FF2D55" stroke-width="2.5"/>
      <!-- Heavy bass speaker cone -->
      <rect x="68" y="98" width="120" height="72" rx="6" fill="#121218" stroke="#F2E600" stroke-width="3"/>
      <circle cx="102" cy="134" r="22" fill="#07070B" stroke="#FF2D55" stroke-width="3"/>
      <circle cx="102" cy="134" r="8" fill="#F2E600"/>
      <circle cx="154" cy="134" r="22" fill="#07070B" stroke="#FF2D55" stroke-width="3"/>
      <circle cx="154" cy="134" r="8" fill="#F2E600"/>
    '''),

    # 11. HKGN 102.0 FM — Cyberpunk Edgerunners vibrant yellow & acid-lime kinetic emblem
    ("radio_hkgn_fm", "#222407", "#080A0F", "#F2E600", "#39FF14", "102.0 FM", "HKGN 102.0", "EDGERUNNERS // 2.5", '''
      <!-- Kinetic Edgerunners slash plate -->
      <polygon points="56,154 80,68 202,68 178,154" fill="#F2E600"/>
      <polygon points="68,144 88,78 188,78 168,144" fill="#080A10"/>
      <text x="128" y="121" text-anchor="middle" font-family="Chakra Petch, sans-serif" font-weight="700" font-size="30" letter-spacing="2" fill="#F2E600">HKGN</text>
      <path d="M52 104 L94 94 M164 134 L208 124" stroke="#39FF14" stroke-width="4"/>
      <path d="M72 162 L188 162" stroke="#FF3EA5" stroke-width="4" stroke-dasharray="16 6"/>
    '''),

    # 12. 103.5 Radio PEBKAC — Underground techno acid-green & cyan glitch terminal skull
    ("radio_pebkac", "#092117", "#050A0A", "#39FF14", "#00E5FF", "103.5 FM", "RADIO", "PEBKAC", '''
      <!-- Terminal brackets -->
      <path d="M74 70 L54 114 L74 158 M182 70 L202 114 L182 158" fill="none" stroke="#39FF14" stroke-width="5" stroke-linecap="round" stroke-linejoin="round"/>
      <!-- Circuit chip / pixel head -->
      <rect x="92" y="76" width="72" height="64" rx="4" fill="#0A1412" stroke="#00E5FF" stroke-width="3"/>
      <rect x="104" y="94" width="16" height="14" fill="#39FF14"/>
      <rect x="136" y="94" width="16" height="14" fill="#39FF14"/>
      <rect x="108" y="120" width="40" height="8" fill="#00E5FF"/>
      <path d="M104 140 L104 158 M120 140 L120 158 M136 140 L136 158 M152 140 L152 158" stroke="#39FF14" stroke-width="3.5"/>
    '''),

    # 13. 106.9 30 Principales — Fiery gold, crimson & neon-magenta Latin sunburst crown
    ("radio_principales", "#29100B", "#09060D", "#FFB000", "#FF3EA5", "106.9 FM", "30 PRINCIPALES", "LATIN // REGGAE", '''
      <!-- Sunburst rays -->
      <g stroke="#FFB000" stroke-width="3.5" stroke-linecap="round">
        <line x1="128" y1="54" x2="128" y2="70"/>
        <line x1="84" y1="68" x2="96" y2="80"/>
        <line x1="172" y1="68" x2="160" y2="80"/>
        <line x1="62" y1="112" x2="78" y2="112"/>
        <line x1="178" y1="112" x2="194" y2="112"/>
      </g>
      <circle cx="128" cy="116" r="46" fill="#18080C" stroke="#FF3EA5" stroke-width="3.5"/>
      <text x="128" y="135" text-anchor="middle" font-family="Chakra Petch, sans-serif" font-weight="700" font-size="52" fill="#FFB000">30</text>
      <rect x="86" y="164" width="84" height="6" rx="2" fill="#39FF14"/>
    '''),

    # 14. 107.3 Morro Rock Radio — Rebellious Samurai cyber-oni mask & red rock riffs
    ("radio_morro_rock", "#280910", "#08060A", "#FF2D55", "#F2E600", "107.3 FM", "MORRO ROCK", "MAXIMUM MIKE", '''
      <!-- Oni horns -->
      <path d="M90 88 L72 56 L104 76 Z" fill="#F2E600"/>
      <path d="M166 88 L184 56 L152 76 Z" fill="#F2E600"/>
      <!-- Samurai cyber mask -->
      <polygon points="86,86 128,72 170,86 164,142 128,170 92,142"
               fill="#14070B" stroke="#FF2D55" stroke-width="3.5"/>
      <polygon points="98,104 122,112 102,118" fill="#F2E600"/>
      <polygon points="158,104 134,112 154,118" fill="#F2E600"/>
      <!-- Fanged jaw guard -->
      <path d="M100 138 L112 128 L120 144 L128 130 L136 144 L144 128 L156 138 L146 154 L128 162 L110 154 Z"
            fill="#FF2D55"/>
    '''),

    # 15. 107.5 Dark Star — Ominous eclipsed black sun & violet/ice-cyan cosmic star rays
    ("radio_dark_star", "#160D2B", "#05050B", "#9D5CFF", "#00E5FF", "107.5 FM", "DARK STAR", "ELECTRONIC // 2.0", '''
      <!-- 4-point dark star rays -->
      <polygon points="128,50 140,104 196,116 140,128 128,176 116,128 60,116 116,104"
               fill="#9D5CFF" fill-opacity="0.88" stroke="#00E5FF" stroke-width="2"/>
      <!-- Diagonal minor rays -->
      <line x1="84" y1="72" x2="172" y2="160" stroke="#00E5FF" stroke-width="2.5" opacity="0.8"/>
      <line x1="172" y1="72" x2="84" y2="160" stroke="#00E5FF" stroke-width="2.5" opacity="0.8"/>
      <!-- Black eclipse core -->
      <circle cx="128" cy="116" r="28" fill="#04050A" stroke="#00E5FF" stroke-width="3.5"/>
      <circle cx="128" cy="116" r="20" fill="none" stroke="#FF3EA5" stroke-width="1.5" stroke-dasharray="6 4"/>
    '''),
]


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    rendered = []
    with tempfile.TemporaryDirectory() as tmp:
        for name, bg1, bg2, c1, c2, freq, t1, t2, emblem in STATIONS:
            svg_path = os.path.join(tmp, f"{name}.svg")
            png_path = os.path.join(OUT_DIR, f"{name}.png")
            with open(svg_path, "w") as f:
                f.write(wrap_svg(bg1, bg2, c1, c2, freq, t1, t2, emblem))
            subprocess.check_call(["rsvg-convert", "-w", "256", "-h", "256", svg_path, "-o", png_path])
            rendered.append(png_path)
    sheet = "/home/stambeto/.gemini/antigravity/brain/22143db2-0d08-41be-832e-fab4a3c61f75/scratch/station_art_sheet.png"
    subprocess.check_call(["magick", "montage", *rendered, "-tile", "5x3", "-geometry", "192x192+6+6", "-background", "#040509", sheet])
    print(f"Rendered {len(rendered)} station logos and contact sheet -> {sheet}")


if __name__ == "__main__":
    main()
