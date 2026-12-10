"""Stand-in for PIL.ImageFont (see __init__.py): not supported; install Pillow for text."""


def __getattr__(name):
    raise NotImplementedError("nopil: ImageFont." + name + " (install Pillow for this script)")
