"""Stand-in for PIL.ImageFilter (see __init__.py): not supported; install Pillow for blur and max filters."""


def __getattr__(name):
    raise NotImplementedError("nopil: ImageFilter." + name + " (install Pillow for this script)")
