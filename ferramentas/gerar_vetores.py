"""Gera os vetores (VectorDrawable) originais do Caça-Estrelas."""
import math, os, sys

RES = sys.argv[1]
D = os.path.join(RES, "drawable")

def f(v):
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return "0" if s == "-0" else s

def estrela(cx, cy, R, r, pontas=5, rot=-90):
    pts = []
    for k in range(pontas * 2):
        a = math.radians(rot + k * 180 / pontas)
        raio = R if k % 2 == 0 else r
        pts.append((cx + raio * math.cos(a), cy + raio * math.sin(a)))
    return "M" + " L".join(f"{f(x)},{f(y)}" for x, y in pts) + " Z"

def brilho(cx, cy, R):
    return estrela(cx, cy, R, R * 0.28, pontas=4, rot=-90)

def circulo(cx, cy, r):
    return f"M{f(cx - r)},{f(cy)} a{f(r)},{f(r)} 0 1,0 {f(2 * r)},0 a{f(r)},{f(r)} 0 1,0 {f(-2 * r)},0 Z"

def linear(x1, y1, x2, y2, *cores):
    itens = "".join(f'\n                <item android:offset="{o}" android:color="{c}" />' for o, c in cores)
    return (f'\n        <aapt:attr name="android:fillColor">\n            <gradient android:type="linear" '
            f'android:startX="{x1}" android:startY="{y1}" android:endX="{x2}" android:endY="{y2}">{itens}\n'
            f'            </gradient>\n        </aapt:attr>\n    ')

def radial(cx, cy, raio, *cores):
    itens = "".join(f'\n                <item android:offset="{o}" android:color="{c}" />' for o, c in cores)
    return (f'\n        <aapt:attr name="android:fillColor">\n            <gradient android:type="radial" '
            f'android:centerX="{cx}" android:centerY="{cy}" android:gradientRadius="{raio}">{itens}\n'
            f'            </gradient>\n        </aapt:attr>\n    ')

def caminho(d, cor=None, grad=None, traco=None, larg=None, extra=""):
    attrs = f'android:pathData="{d}"'
    if cor:
        attrs += f' android:fillColor="{cor}"'
    if traco:
        attrs += f' android:strokeColor="{traco}" android:strokeWidth="{larg}" android:strokeLineJoin="round"'
    attrs += extra
    if grad:
        return f"    <path {attrs}>{grad}</path>\n"
    return f"    <path {attrs} />\n"

def vetor(nome, tam, viewport, corpo, comentario):
    xml = ('<?xml version="1.0" encoding="utf-8"?>\n'
           f"<!-- {comentario} -->\n"
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
           '    xmlns:aapt="http://schemas.android.com/aapt"\n'
           f'    android:width="{tam}dp"\n    android:height="{tam}dp"\n'
           f'    android:viewportWidth="{viewport}"\n    android:viewportHeight="{viewport}">\n'
           f"{corpo}</vector>\n")
    if "aapt:attr" not in corpo:
        xml = xml.replace('\n    xmlns:aapt="http://schemas.android.com/aapt"', "")
    with open(os.path.join(D, nome + ".xml"), "w", encoding="utf-8") as arq:
        arq.write(xml)

# ---------------------------------------------------------------- itens do jogo (48x48)
vetor("ic_item_estrela", 48, 48,
      caminho(circulo(24, 25, 23), grad=radial(24, 25, 23, (0, "#66FFE082"), (1, "#00FFE082")))
      + caminho(estrela(24, 25.5, 19, 8.6), grad=linear(24, 6, 24, 44, (0, "#FFFFF59D"), (1, "#FFFFB300")),
                traco="#FFFF8F00", larg=2)
      + caminho(estrela(24, 25.5, 8, 3.6), cor="#55FFFFFF")
      + caminho(circulo(19.5, 19.5, 2.2), cor="#CCFFFFFF"),
      "Estrela comum: +10 pontos")

vetor("ic_item_estrela_dourada", 48, 48,
      caminho(circulo(24, 25, 23), grad=radial(24, 25, 23, (0, "#99FFAB40"), (1, "#00FF6D00")))
      + caminho(estrela(24, 25.5, 19, 8.6), grad=linear(24, 6, 24, 44, (0, "#FFFFE57F"), (1, "#FFFF6D00")),
                traco="#FFBF360C", larg=2)
      + caminho(estrela(24, 25.5, 9, 4), cor="#66FFFFFF")
      + caminho(brilho(7.5, 9, 4.5), cor="#FFFFFFFF")
      + caminho(brilho(41, 11, 3.5), cor="#FFFFF9C4")
      + caminho(brilho(41.5, 41, 3), cor="#FFFFFFFF"),
      "Estrela dourada (rara): +30 pontos")

relogio = (caminho(circulo(24, 27, 23), grad=radial(24, 27, 23, (0, "#664DD0E1"), (1, "#004DD0E1")))
           + caminho("M20.5,3.5h7v4.5h-7z", cor="#FFB2EBF2")
           + caminho("M34.6,9.2l2.6,-2.6 3,3 -2.6,2.6z", cor="#FFB2EBF2")
           + caminho(circulo(24, 27, 16.5), grad=linear(24, 10, 24, 44, (0, "#FF80DEEA"), (1, "#FF00838F")),
                     traco="#FF006064", larg=1.5)
           + caminho(circulo(24, 27, 12.5), cor="#FFE0F7FA")
           + caminho("M23,16.5h2v3h-2z M23,34.5h2v3h-2z M13.5,26h3v2h-3z M31.5,26h3v2h-3z", cor="#FF006064")
           + '    <path android:pathData="M24,27 L24,18.5" android:strokeColor="#FF006064" android:strokeWidth="2.4" android:strokeLineCap="round" />\n'
           + '    <path android:pathData="M24,27 L30,30.5" android:strokeColor="#FF006064" android:strokeWidth="2.4" android:strokeLineCap="round" />\n'
           + caminho(circulo(24, 27, 2), cor="#FFFF7043"))
vetor("ic_item_relogio", 48, 48, relogio, "Relógio (raro): +3 segundos")

meteoro = (caminho(circulo(20, 29, 19), grad=radial(20, 29, 19, (0, "#55FF5252"), (1, "#00FF5252")))
           + caminho("M10.5,20.5 L45,3 L28.5,37.5 Z", grad=linear(19, 29, 44, 4, (0, "#FFFF9800"), (0.55, "#AAFF5722"), (1, "#00FF5722")))
           + caminho("M14.5,23.5 L40,7.5 L25.5,33.5 Z", grad=linear(19, 29, 40, 8, (0, "#FFFFF176"), (1, "#00FFF176")))
           + caminho(circulo(19, 29, 12), grad=linear(12, 20, 27, 39, (0, "#FFA1887F"), (1, "#FF4E342E")),
                     traco="#FFFF5252", larg=2)
           + caminho(circulo(15, 26, 2.6), cor="#AA3E2723")
           + caminho(circulo(22.5, 33.5, 2.1), cor="#AA3E2723")
           + caminho(circulo(22, 23.5, 1.5), cor="#AA3E2723")
           + caminho(circulo(14.5, 33, 1.2), cor="#AA3E2723"))
vetor("ic_item_meteoro", 48, 48, meteoro, "Meteoro: -15 pontos e -1 vida")

# ---------------------------------------------------------------- ícone do app (adaptativo, 108x108)
fundo = '    <path android:pathData="M0,0h108v108h-108z">' + linear(54, 0, 54, 108, (0, "#FF0B1026"), (0.6, "#FF1B1F4B"), (1, "#FF3A1F5D")) + "</path>\n"
for (x, y, r) in [(18, 20, 1.2), (88, 16, 1.0), (24, 86, 1.0), (92, 80, 1.3), (14, 54, 0.8), (96, 48, 0.8), (60, 12, 0.7), (48, 96, 0.9)]:
    fundo += caminho(circulo(x, y, r), cor="#CCFFFFFF")
vetor("ic_launcher_background", 108, 108, fundo, "Fundo do ícone: céu noturno")

frente = (caminho(estrela(54, 56, 30, 13.5), grad=linear(54, 26, 54, 86, (0, "#FFFFF59D"), (1, "#FFFFB300")),
                  traco="#FFFF8F00", larg=3)
          + caminho(estrela(54, 56, 12, 5.4), cor="#55FFFFFF")
          + caminho(circulo(46, 46, 3), cor="#CCFFFFFF")
          + caminho(brilho(77, 35, 5.5), cor="#FFFFFFFF")
          + caminho(brilho(31, 76, 3.5), cor="#FFFFF9C4"))
vetor("ic_launcher_foreground", 108, 108, frente, "Frente do ícone: a estrela do Caça-Estrelas")
vetor("ic_launcher_monochrome", 108, 108,
      caminho(estrela(54, 56, 30, 13.5), cor="#FF000000") + caminho(brilho(77, 35, 5.5), cor="#FF000000"),
      "Ícone monocromático (temas do Android 13+)")

# ---------------------------------------------------------------- ícones de interface (24x24, brancos; cor via tint)
ICONES = {
    "ic_pause": "M6,19h4V5H6v14zM14,5v14h4V5h-4z",
    "ic_play": "M8,5v14l11,-7z",
    "ic_historico": "M13,3c-4.97,0 -9,4.03 -9,9H1l3.89,3.89 0.07,0.14L9,12H6c0,-3.87 3.13,-7 7,-7s7,3.13 7,7 -3.13,7 -7,7c-1.93,0 -3.68,-0.79 -4.94,-2.06l-1.42,1.42C8.27,19.99 10.51,21 13,21c4.97,0 9,-4.03 9,-9s-4.03,-9 -9,-9zM12,8v5l4.28,2.54 0.72,-1.21 -3.5,-2.08V8H12z",
    "ic_editar": "M3,17.25V21h3.75L17.81,9.94l-3.75,-3.75L3,17.25zM20.71,7.04c0.39,-0.39 0.39,-1.02 0,-1.41l-2.34,-2.34c-0.39,-0.39 -1.02,-0.39 -1.41,0l-1.83,1.83 3.75,3.75 1.83,-1.83z",
    "ic_config": "M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94c0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0.48,0.41h3.84c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6S13.98,15.6 12,15.6z",
    "ic_som_ligado": "M3,9v6h4l5,5V4L7,9H3zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02zM14,3.23v2.06c2.89,0.86 5,3.54 5,6.71s-2.11,5.85 -5,6.71v2.06c4.01,-0.91 7,-4.49 7,-8.77s-2.99,-7.86 -7,-8.77z",
    "ic_som_desligado": "M16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v2.21l2.45,2.45c0.03,-0.2 0.05,-0.41 0.05,-0.63zM19,12c0,0.94 -0.2,1.82 -0.54,2.64l1.51,1.51C20.63,14.91 21,13.5 21,12c0,-4.28 -2.99,-7.86 -7,-8.77v2.06c2.89,0.86 5,3.54 5,6.71zM4.27,3L3,4.27 7.73,9H3v6h4l5,5v-6.73l4.25,4.25c-0.67,0.52 -1.42,0.93 -2.25,1.18v2.06c1.38,-0.31 2.63,-0.95 3.69,-1.81L19.73,21 21,19.73l-9,-9L4.27,3zM12,4L9.91,6.09 12,8.18V4z",
    "ic_coracao": "M12,21.35l-1.45,-1.32C5.4,15.36 2,12.28 2,8.5 2,5.42 4.42,3 7.5,3c1.74,0 3.41,0.81 4.5,2.09C13.09,3.81 14.76,3 16.5,3 19.58,3 22,5.42 22,8.5c0,3.78 -3.4,6.86 -8.55,11.54L12,21.35z",
    "ic_coracao_vazio": "M16.5,3c-1.74,0 -3.41,0.81 -4.5,2.09C10.91,3.81 9.24,3 7.5,3 4.42,3 2,5.42 2,8.5c0,3.78 3.4,6.86 8.55,11.54L12,21.35l1.45,-1.32C18.6,15.36 22,12.28 22,8.5 22,5.42 19.58,3 16.5,3zM12.1,18.55l-0.1,0.1 -0.1,-0.1C7.14,14.24 4,11.39 4,8.5 4,6.5 5.5,5 7.5,5c1.54,0 3.04,0.99 3.57,2.36h1.87C13.46,5.99 14.96,5 16.5,5c2,0 3.5,1.5 3.5,3.5 0,2.89 -3.14,5.74 -7.9,10.05z",
    "ic_trofeu": "M19,5h-2V3H7v2H5C3.9,5 3,5.9 3,7v1c0,2.55 1.92,4.63 4.39,4.94 0.63,1.5 1.98,2.63 3.61,2.96V19H7v2h10v-2h-4v-3.1c1.63,-0.33 2.98,-1.46 3.61,-2.96C19.08,12.63 21,10.55 21,8V7C21,5.9 20.1,5 19,5zM5,8V7h2v3.82C5.84,10.4 5,9.3 5,8zM19,8c0,1.3 -0.84,2.4 -2,2.82V7h2V8z",
    "ic_nuvem_off": "M19.35,10.04C18.67,6.59 15.64,4 12,4c-1.48,0 -2.85,0.43 -4.01,1.17l1.46,1.46C10.21,6.23 11.08,6 12,6c3.04,0 5.5,2.46 5.5,5.5v0.5H19c1.66,0 3,1.34 3,3 0,1.13 -0.64,2.11 -1.56,2.62l1.45,1.45C23.16,18.16 24,16.68 24,15c0,-2.64 -2.05,-4.78 -4.65,-4.96zM3,5.27l2.75,2.74C2.56,8.15 0,10.77 0,14c0,3.31 2.69,6 6,6h11.73l2,2L21,20.73 4.27,4 3,5.27zM7.73,10l8,8H6c-2.21,0 -4,-1.79 -4,-4s1.79,-4 4,-4h1.73z",
    "ic_caixa_vazia": "M19,3H4.99C3.89,3 3.01,3.9 3.01,5L3,19c0,1.1 0.89,2 1.99,2H19c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3zM19,15h-4c0,1.66 -1.35,3 -3,3s-3,-1.34 -3,-3H4.99V5H19v10z",
    "ic_codigo": "M9.4,16.6L4.8,12l4.6,-4.6L8,6l-6,6 6,6 1.4,-1.4zM14.6,16.6l4.6,-4.6 -4.6,-4.6L16,6l6,6 -6,6 -1.4,-1.4z",
    "ic_ajuda": "M11,18h2v-2h-2v2zM12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8zM12,6c-2.21,0 -4,1.79 -4,4h2c0,-1.1 0.9,-2 2,-2s2,0.9 2,2c0,2 -3,1.75 -3,5h2c0,-2.25 3,-2.5 3,-5 0,-2.21 -1.79,-4 -4,-4z",
    "ic_atualizar": "M17.65,6.35C16.2,4.9 14.21,4 12,4c-4.42,0 -7.99,3.58 -7.99,8s3.57,8 7.99,8c3.73,0 6.84,-2.55 7.73,-6h-2.08c-0.82,2.33 -3.04,4 -5.65,4 -3.31,0 -6,-2.69 -6,-6s2.69,-6 6,-6c1.66,0 3.14,0.69 4.22,1.78L13,11h7V4l-2.35,2.35z",
    "ic_lixeira": "M6,19c0,1.1 0.9,2 2,2h8c1.1,0 2,-0.9 2,-2V7H6v12zM19,4h-3.5l-1,-1h-5l-1,1H5v2h14V4z",
    "ic_pessoa": "M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM12,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z",
    "ic_cronometro": "M15,1H9v2h6V1zM11,14h2V8h-2v6zM19.03,7.39l1.42,-1.42c-0.43,-0.51 -0.9,-0.99 -1.41,-1.41l-1.42,1.42C16.07,4.74 14.12,4 12,4c-4.97,0 -9,4.03 -9,9s4.02,9 9,9 9,-4.03 9,-9c0,-2.12 -0.74,-4.07 -1.97,-5.61zM12,20c-3.87,0 -7,-3.13 -7,-7s3.13,-7 7,-7 7,3.13 7,7 -3.13,7 -7,7z",
    "ic_voltar": "M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z",
    "ic_raio": "M7,2v11h3v9l7,-12h-4l4,-8z",
    "ic_nivel": "M16,6l2.29,2.29 -4.88,4.88 -4,-4L2,16.59 3.41,18l6,-6 4,4 6.3,-6.29L22,12V6z",
    "ic_check": "M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z",
    "ic_aviso": "M1,21h22L12,2 1,21zM13,18h-2v-2h2v2zM13,14h-2v-4h2v4z",
    "ic_camera": "M12,15.2m-3.2,0a3.2,3.2 0,1 1,6.4 0a3.2,3.2 0,1 1,-6.4 0M9,2L7.17,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2h-3.17L15,2H9zM12,17c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5 5,2.24 5,5 -2.24,5 -5,5z",
}
for nome, d in ICONES.items():
    vetor(nome, 24, 24, caminho(d, cor="@android:color/white"), "Ícone de interface (Material Icons, licença Apache 2.0)")

print("vetores gerados:", len(os.listdir(D)))
