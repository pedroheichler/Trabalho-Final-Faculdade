"""Gera os efeitos sonoros (sintetizados, originais) do Caça-Estrelas em WAV 16-bit mono."""
import math, random, struct, sys, wave, os

TAXA = 22050
destino = sys.argv[1]
random.seed(3)

def onda(tipo, fase):
    s = math.sin(fase)
    if tipo == "seno":
        return s
    if tipo == "triangulo":
        return 2 / math.pi * math.asin(s)
    if tipo == "quadrada":
        return 0.6 if s >= 0 else -0.6
    raise ValueError(tipo)

def nota(freq_ini, freq_fim, dur, tipo="seno", ataque=0.004, decaimento=6.0, vibrato=0.0, volume=1.0):
    n = int(TAXA * dur)
    amostras, fase = [], 0.0
    for i in range(n):
        t = i / TAXA
        p = i / max(1, n - 1)
        f = freq_ini * (freq_fim / freq_ini) ** p
        if vibrato:
            f *= 1 + vibrato * math.sin(2 * math.pi * 6 * t)
        fase += 2 * math.pi * f / TAXA
        env = min(1.0, t / ataque) * math.exp(-decaimento * t)
        fim = min(1.0, (n - i) / (TAXA * 0.01))  # fade-out de 10 ms evita estalo
        amostras.append(volume * env * fim * (onda(tipo, fase) + 0.25 * onda("seno", 2 * fase)))
    return amostras

def ruido(dur, decaimento=12.0, volume=0.5):
    n = int(TAXA * dur)
    return [volume * math.exp(-decaimento * i / TAXA) * (random.random() * 2 - 1) for i in range(n)]

def silencio(dur):
    return [0.0] * int(TAXA * dur)

def mixar(*faixas):
    n = max(len(f) for f in faixas)
    return [sum(f[i] for f in faixas if i < len(f)) for i in range(n)]

def concat(*partes):
    out = []
    for p in partes:
        out.extend(p)
    return out

def deslocar(amostras, atraso):
    return silencio(atraso) + amostras

def salvar(nome, amostras, pico=0.72):
    maior = max(abs(a) for a in amostras) or 1.0
    with wave.open(os.path.join(destino, nome + ".wav"), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(TAXA)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, a / maior * pico)) * 32767)) for a in amostras))

# Estrela comum: "plim" curto subindo
salvar("acerto", nota(880, 1760, 0.12, "seno", decaimento=18))
# Estrela dourada: arpejo brilhante
salvar("dourada", mixar(*[deslocar(nota(f, f, 0.16, "triangulo", decaimento=14), k * 0.05)
                         for k, f in enumerate([1047, 1319, 1568, 2093])]), pico=0.65)
# Relógio: tique-taque + brilho
salvar("relogio", mixar(nota(1800, 1800, 0.03, "quadrada", decaimento=60),
                        deslocar(nota(1200, 1200, 0.03, "quadrada", decaimento=60), 0.09),
                        deslocar(nota(2637, 2637, 0.25, "seno", decaimento=10, volume=0.6), 0.16)), pico=0.6)
# Meteoro: explosão grave descendo
salvar("erro", mixar(nota(300, 90, 0.32, "quadrada", decaimento=7), ruido(0.3, decaimento=14, volume=0.9)), pico=0.8)
# Subiu de nível: arpejo ascendente
salvar("nivel", mixar(*[deslocar(nota(f, f, 0.18 if k < 3 else 0.35, "triangulo", decaimento=8), k * 0.07)
                       for k, f in enumerate([523, 659, 784, 1047])]), pico=0.6)
# Últimos segundos: tique suave
salvar("tique", nota(1000, 1000, 0.04, "seno", decaimento=50), pico=0.5)
# Contagem regressiva 3-2-1 e largada
salvar("contagem", nota(660, 660, 0.14, "triangulo", decaimento=10), pico=0.55)
salvar("largada", nota(990, 990, 0.32, "triangulo", decaimento=5), pico=0.6)
# Fim de jogo: descendo
salvar("fim", concat(*[nota(f, f, 0.16, "triangulo", decaimento=7) for f in [784, 659, 523, 392]]), pico=0.6)
# Novo recorde: fanfarra
salvar("recorde", concat(nota(523, 523, 0.11, "triangulo", decaimento=4), nota(659, 659, 0.11, "triangulo", decaimento=4),
                         nota(784, 784, 0.11, "triangulo", decaimento=4),
                         mixar(nota(1047, 1047, 0.55, "triangulo", decaimento=2.5, vibrato=0.01),
                               nota(1568, 1568, 0.55, "seno", decaimento=3, volume=0.35))), pico=0.65)
print("ok:", sorted(os.listdir(destino)))
