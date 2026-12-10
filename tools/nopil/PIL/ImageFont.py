"""Stand-in for PIL.ImageFont (see __init__.py): fonts load as placeholders so scripts that set up fonts at import
still import; drawing text needs the real Pillow (ImageDraw.text raises)."""


class _Font:
    def __init__(self, *args, **kwargs):
        self.args = args


def load_default(*args, **kwargs):
    return _Font(*args)


def truetype(*args, **kwargs):
    return _Font(*args)


def __getattr__(name):
    raise NotImplementedError("nopil: ImageFont." + name + " (install Pillow for this script)")
