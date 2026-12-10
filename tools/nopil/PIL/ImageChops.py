"""Stand-in for PIL.ImageChops (see __init__.py): add only."""
from . import Image as _I


def add(a, b, scale=1.0, offset=0):
    out = a.copy()
    if a.mode == "L":
        out.data = [max(0, min(255, int((x + y) / scale + offset))) for x, y in zip(a.data, b.data)]
    else:
        out.data = [tuple(max(0, min(255, int((x[i] + y[i]) / scale + offset))) for i in range(len(x)))
                    for x, y in zip(a.data, b.data)]
    return out


__all__ = ["add", "_I"]
