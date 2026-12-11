#!/usr/bin/env python3
"""Schreibt plugin/src/main/resources/inhalte-fassungen.txt.

Die Datei listet die Prüfsummen (SHA-256) aller Fassungen der mitgelieferten Dateien, die es in der
Git-Historie gab: config.yml, npcs.yml, die Inhalte (kreaturen.yml, items.yml, laden.yml,
bewohner.yml, briefe.yml, feste.yml …), alle Dialoge und die englischen Fassungen unter sprache/en/. Das Plugin erkennt damit beim Update, ob eine
Datei im Datenordner eines Servers noch eine unveränderte alte Fassung ist (dann ersetzt es sie) oder
ob der Admin sie geändert hat (dann bleibt sie, und die neue Fassung kommt als .neu daneben).

Seit Version 0.4 merkt sich das Plugin die zuletzt mitgebrachte Fassung selbst (inhalte-stand.txt).
Die Liste braucht es also vor allem für Server, die von 0.1 bis 0.3 kommen. Vor einem Release
schadet ein neuer Lauf trotzdem nicht:

    python3 tools/inhalte_fassungen.py
"""
import hashlib
import pathlib
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
RES = "plugin/src/main/resources/"
ZIEL = ROOT / RES / "inhalte-fassungen.txt"
EN = "sprache/en/"  # englische Dialoge und Texte, gleiche Namen wie die deutschen
FESTE = ["config.yml", "npcs.yml", "kreaturen.yml", "items.yml", "laden.yml", "bewohner.yml", "briefe.yml",
         "feste.yml", "projekte.yml", "moebel.yml", "lindengasse.yml", "cafe.yml"]


def git(*args: str) -> bytes:
    return subprocess.run(["git", *args], cwd=ROOT, check=True, capture_output=True).stdout


def dateien() -> list[str]:
    """Alle Pfade (relativ zu den Ressourcen), die es je gab: feste Dateien und alle Dialoge."""
    pfade = set()
    for zeile in git("log", "--all", "--format=", "--name-only", "--", RES).decode().splitlines():
        if not zeile.startswith(RES):
            continue
        rel = zeile[len(RES):]
        if rel in FESTE or (rel.startswith(("dialoge/", EN + "dialoge/")) and rel.endswith(".yml")):
            pfade.add(rel)
        elif rel.startswith(EN) and rel[len(EN):] in FESTE:
            pfade.add(rel)  # englische Texte der Inhaltsdateien
    return sorted(pfade)


def main() -> int:
    zeilen = []
    for rel in dateien():
        gesehen = set()
        for commit in git("log", "--all", "--format=%H", "--", RES + rel).decode().split():
            try:
                daten = git("show", f"{commit}:{RES}{rel}")
            except subprocess.CalledProcessError:
                continue  # in diesem Commit gelöscht
            summe = hashlib.sha256(daten).hexdigest()
            if summe not in gesehen:
                gesehen.add(summe)
                zeilen.append(f"{summe}  {rel}")
    kopf = [
        "# Alle bisher mitgelieferten Fassungen der Dateien im Datenordner (SHA-256, Pfad).",
        "# Erzeugt von tools/inhalte_fassungen.py aus der Git-Historie. Nicht von Hand ändern.",
    ]
    ZIEL.write_text("\n".join(kopf + zeilen) + "\n", encoding="utf-8")
    print(f"{len(zeilen)} Fassungen von {len(dateien())} Dateien nach {ZIEL.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
