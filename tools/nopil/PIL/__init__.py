"""A small stand-in for the parts of Pillow that DA's block-texture scripts use (#78). Not Pillow.

tools/hdkit.py puts tools/nopil on sys.path only when the real Pillow is missing, so `from PIL import Image` keeps
working on a machine without Pillow. Covers Image (new, open, save, load, getpixel / putpixel, copy, crop, paste,
convert, getdata / putdata, split / merge, resize NEAREST, alpha_composite, point, getchannel, putalpha, transpose)
and ImageDraw (point, line, rectangle, polygon). Anything else raises NotImplementedError: install Pillow for those
scripts (mockup sheets, text, blur). Pixels go through tools/pngio.py.
"""
__version__ = "0.0-da-stand-in"
