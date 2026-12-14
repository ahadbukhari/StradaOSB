#!/usr/bin/env python3
"""Arma las páginas de contenido de stradaos.org (guía, preguntas, novedades, acerca de).

- El cuerpo de cada página está en docs/web/<página>.html, con un bloque <!--es--> y otro <!--en-->.
- Novedades se arma sola con changelogs/*.md (el más nuevo arriba), así cada versión aparece al publicarla.
- Todas comparten la cabecera, la navegación, los espacios de anuncios (invisibles hasta configurar ads.js) y el pie.

Uso: python3 .github/scripts/paginas.py   (lo corre pages.yml antes de publicar; también se puede correr a mano).
"""
import html
import json
import os
import re
import sys
import urllib.request

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
SITE = os.path.join(ROOT, 'site')
SRC = os.path.join(ROOT, 'docs', 'web')

PAGES = [  # archivo, título es, título en, descripción es, descripción en
    ('guia.html', 'Guía de instalación y uso', 'Install and user guide',
     'Cómo instalar StradaOS en la pantalla Android de tu carro con una USB, fijarlo como inicio y configurar mapa, música, Android Auto, temas y escáner OBD-II.',
     'How to install StradaOS on your car\'s Android screen with a USB stick, set it as home and set up maps, music, Android Auto, themes and the OBD-II scanner.'),
    ('preguntas.html', 'Preguntas frecuentes', 'Frequently asked questions',
     'Respuestas a lo que más preguntan sobre StradaOS: compatibilidad, Android Auto, CarPlay, Bluetooth, mapas, temas, privacidad y cómo desinstalarlo.',
     'Answers to the most common questions about StradaOS: compatibility, Android Auto, CarPlay, Bluetooth, maps, themes, privacy and how to uninstall it.'),
    ('novedades.html', 'Novedades de cada versión', 'What\'s new in each version',
     'Todo lo que cambió en cada versión de StradaOS, el launcher gratis y de código abierto para pantallas Android de carro.',
     'Everything that changed in each version of StradaOS, the free and open-source launcher for Android car screens.'),
    ('acerca.html', 'Acerca de StradaOS', 'About StradaOS',
     'Quién hace StradaOS, por qué nació, cómo se financia y cómo puedes ayudar.',
     'Who makes StradaOS, why it was born, how it is funded and how you can help.'),
]

NAV = [('./', 'Inicio', 'Home'), ('guia.html', 'Guía', 'Guide'), ('preguntas.html', 'Preguntas', 'FAQ'),
       ('novedades.html', 'Novedades', 'What\'s new'), ('acerca.html', 'Acerca de', 'About'),
       ('privacidad.html', 'Privacidad', 'Privacy')]


def chrome(fname, t_es, t_en, d_es, d_en, body_es, body_en):
    nav = ''.join('<a href="%s"%s><span data-l="es">%s</span><span data-l="en">%s</span></a>'
                  % (h, ' class="on"' if h == fname else '', es, en) for h, es, en in NAV)
    titles = json.dumps({'es': t_es + ' · StradaOS', 'en': t_en + ' · StradaOS'}, ensure_ascii=False)
    return f'''<!DOCTYPE html>
<html lang="es">
<head>
<meta charset="utf-8"/>
<meta content="width=device-width, initial-scale=1, viewport-fit=cover" name="viewport"/>
<title>{html.escape(t_es)} · StradaOS</title>
<meta content="{html.escape(d_es)}" name="description"/>
<meta content="#0A0B0E" name="theme-color"/>
<meta content="StradaOS" property="og:site_name"/>
<meta content="{html.escape(t_es)} · StradaOS" property="og:title"/>
<meta content="{html.escape(d_es)}" property="og:description"/>
<meta content="https://stradaos.org/img/og.png" property="og:image"/>
<meta content="https://stradaos.org/{fname}" property="og:url"/>
<link href="img/favicon.png" rel="icon"/>
<link href="https://stradaos.org/{fname}" rel="canonical"/>
<link href="doc.css" rel="stylesheet"/>
<meta content="ca-pub-6147538339346917" name="google-adsense-account"/>
<script async crossorigin="anonymous" src="https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js?client=ca-pub-6147538339346917"></script>
</head>
<body>
<div class="wrap">
<div class="top">
<a class="home" href="./"><img alt="" src="img/logo-192.png"/><b>StradaOS</b></a>
<div class="lang"><button data-set="es" type="button">Español</button><button data-set="en" type="button">English</button></div>
</div>
<nav class="nav">{nav}</nav>

<!-- ───────────────────────── ESPAÑOL ───────────────────────── -->
<main data-l="es">
{body_es.strip()}
</main>

<!-- ───────────────────────── ENGLISH ───────────────────────── -->
<main data-l="en">
{body_en.strip()}
</main>

<div class="foot">
<p><span data-l="es">StradaOS es gratis, de código abierto (GPL-3.0) y no se vende. Descárgalo solo desde esta página o desde <a href="https://github.com/lordnordic-debug/StradaOS/releases">GitHub</a>. Hecho en Colombia 🇨🇴.</span><span data-l="en">StradaOS is free, open source (GPL-3.0) and not for sale. Only download it from this site or from <a href="https://github.com/lordnordic-debug/StradaOS/releases">GitHub</a>. Made in Colombia 🇨🇴.</span></p>
<p><span data-l="es">Proyecto independiente, no afiliado a Google, Apple ni a ningún fabricante. Android Auto es marca de Google LLC y CarPlay, de Apple Inc.</span><span data-l="en">Independent project, not affiliated with Google, Apple or any manufacturer. Android Auto is a trademark of Google LLC and CarPlay of Apple Inc.</span></p>
</div>
</div>
<script>
(function(){{
  var T={titles};
  var q=(location.search.match(/[?&]lang=(es|en)/)||[])[1];
  var l=q||((navigator.language||'es').toLowerCase().indexOf('es')===0?'es':'en');
  function set(x){{document.documentElement.lang=x;document.title=T[x];
    var b=document.querySelectorAll('.lang button');for(var i=0;i<b.length;i++)b[i].className=b[i].getAttribute('data-set')===x?'on':'';}}
  set(l);
  var b=document.querySelectorAll('.lang button');for(var i=0;i<b.length;i++)b[i].onclick=function(){{set(this.getAttribute('data-set'));}};
}})();
</script>
<script defer src="ads.js"></script>
</body>
</html>
'''


AD = '<div class="ad-slot" aria-hidden="true"></div>'


def split(src):
    s = open(src, encoding='utf-8').read()
    es = re.search(r'<!--es-->(.*?)<!--/es-->', s, re.S).group(1)
    en = re.search(r'<!--en-->(.*?)<!--/en-->', s, re.S).group(1)
    return es.replace('<!--ad-->', AD), en.replace('<!--ad-->', AD)


# ───────────────────────── novedades desde changelogs/ ─────────────────────────

def vkey(v):
    return tuple(int(x) for x in re.findall(r'\d+', v))


def inline(t):
    t = html.escape(t, quote=False)
    t = re.sub(r'\*\*(.+?)\*\*', r'<b>\1</b>', t)
    t = re.sub(r'(?<![\w*])\*(?!\s)(.+?)(?<!\s)\*(?![\w*])', r'<i>\1</i>', t)
    t = re.sub(r'`([^`]+)`', r'<code>\1</code>', t)
    t = re.sub(r'\[([^\]]+)\]\((https?://[^)\s]+)\)', r'<a href="\2" rel="noopener">\1</a>', t)
    return t


def md(text):
    out, ul = [], False
    for line in text.replace('\r', '').split('\n'):
        st = line.strip()
        if not st or st.startswith('# ') or st.startswith('[](#'):
            if ul and not st:
                out.append('</ul>')
                ul = False
            continue
        if st.startswith(('- ', '* ')):
            if not ul:
                out.append('<ul>')
                ul = True
            out.append('<li>' + inline(st[2:]) + '</li>')
        elif line.startswith('  ') and ul and out:
            out[-1] = out[-1][:-5] + ' ' + inline(st) + '</li>'
        elif st.startswith('## ') or st.startswith('### '):
            if ul:
                out.append('</ul>')
                ul = False
            out.append('<h3>' + inline(st.lstrip('#').strip()) + '</h3>')
        else:
            if ul:
                out.append('</ul>')
                ul = False
            out.append('<p>' + inline(st) + '</p>')
    if ul:
        out.append('</ul>')
    return '\n'.join(out)


def release_dates():
    """Fecha de cada versión desde la API de GitHub (si no hay internet, sin fechas)."""
    dates = {}
    tok = os.environ.get('GITHUB_TOKEN')
    for page in range(1, 4):
        try:
            rq = urllib.request.Request('https://api.github.com/repos/lordnordic-debug/StradaOS/releases?per_page=100&page=%d' % page,
                                        headers=dict({'Accept': 'application/vnd.github+json'}, **({'Authorization': 'Bearer ' + tok} if tok else {})))
            rel = json.load(urllib.request.urlopen(rq, timeout=20))
        except Exception as e:
            print('sin fechas de GitHub:', e, file=sys.stderr)
            break
        if not rel:
            break
        for r in rel:
            tag = (r.get('tag_name') or '').lstrip('v')
            if re.match(r'^\d+\.\d+\.\d+$', tag) and r.get('published_at'):
                dates[tag] = r['published_at'][:10]
    return dates


MES_ES = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre']
MES_EN = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December']


def novedades():
    d = os.path.join(ROOT, 'changelogs')
    vers = sorted([f[:-3] for f in os.listdir(d) if re.match(r'^\d+\.\d+\.\d+\.md$', f)], key=vkey, reverse=True)
    dates = release_dates()
    es, en = [], []
    es.append('<h1>Novedades de cada versión</h1>\n<p class="muted">StradaOS se actualiza solo: cuando sale una versión, la pantalla te avisa con un código QR. Aquí está todo lo que cambió, de la más nueva a la más antigua.</p>\n<a class="btn" href="./#instalar">Descargar la última versión</a>')
    en.append('<h1>What\'s new in each version</h1>\n<p class="muted">StradaOS updates itself: when a version comes out, the screen tells you with a QR code. Here is everything that changed, newest first.</p>\n<a class="btn" href="./#instalar">Download the latest version</a>')
    for k, v in enumerate(vers):
        s = open(os.path.join(d, v + '.md'), encoding='utf-8').read()
        parts = re.split(r'\n\[\]\(#lang-en\)\n', s, maxsplit=1)
        p_es, p_en = parts[0], parts[1] if len(parts) > 1 else parts[0]
        dt = dates.get(v)
        de = dn = ''
        if dt:
            y, m, dd = dt.split('-')
            de = ' <span class="muted">· %d de %s de %s</span>' % (int(dd), MES_ES[int(m) - 1], y)
            dn = ' <span class="muted">· %s %d, %s</span>' % (MES_EN[int(m) - 1], int(dd), y)
        es.append('<h2 id="v%s">StradaOS %s%s</h2>\n%s' % (v, v, de, md(p_es)))
        en.append('<h2 id="v%s">StradaOS %s%s</h2>\n%s' % (v, v, dn, md(p_en)))
        if k in (1, 5, 11, 19, 29):
            es.append(AD)
            en.append(AD)
    return '\n\n'.join(es), '\n\n'.join(en)


def main():
    urls = ['', 'privacidad.html']
    for fname, t_es, t_en, d_es, d_en in PAGES:
        if fname == 'novedades.html':
            b_es, b_en = novedades()
        else:
            b_es, b_en = split(os.path.join(SRC, fname))
        open(os.path.join(SITE, fname), 'w', encoding='utf-8').write(chrome(fname, t_es, t_en, d_es, d_en, b_es, b_en))
        urls.append(fname)
        print('ok', fname)
    sm = ['<?xml version="1.0" encoding="UTF-8"?>', '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">']
    sm += ['  <url><loc>https://stradaos.org/%s</loc></url>' % u for u in urls]
    sm.append('</urlset>')
    open(os.path.join(SITE, 'sitemap.xml'), 'w', encoding='utf-8').write('\n'.join(sm) + '\n')
    open(os.path.join(SITE, 'robots.txt'), 'w', encoding='utf-8').write('User-agent: *\nAllow: /\nDisallow: /probar/\n\nSitemap: https://stradaos.org/sitemap.xml\n')


if __name__ == '__main__':
    main()
