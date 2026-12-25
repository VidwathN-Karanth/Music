"""Photo cleanup reference, tested on samples/kannada_notation_page.jpg.
Usage: python cleanup.py input.jpg output.jpg [clean|gentle]
Needs: pip install opencv-python numpy
"""
import sys
import cv2
import numpy as np


def background(im):
    """Paper colour across the page: shrink, erase the writing, smooth, enlarge."""
    h, w = im.shape[:2]
    s = cv2.resize(im, (w // 4, h // 4), interpolation=cv2.INTER_AREA)
    s = cv2.morphologyEx(s, cv2.MORPH_CLOSE, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (25, 25)))
    s = cv2.GaussianBlur(cv2.medianBlur(s, 21), (0, 0), 8)
    return cv2.resize(s, (w, h), interpolation=cv2.INTER_CUBIC)


def levels(im, black, white):
    lut = np.clip((np.arange(256) - black) / (white - black), 0, 1)
    return cv2.LUT(im, (255 * lut).astype(np.uint8))


def gentle(flat):
    return levels(flat, 60, 232)


def clean(flat, sure=135, maybe=180, min_sure_pixels=4):
    """Keep a faint mark only if it touches definite ink. Dots matter, so the
    minimum is tiny: never raise it to remove specks."""
    dark = cv2.GaussianBlur(flat.min(axis=2), (0, 0), 0.7)  # darkest channel keeps red ink
    n, labels = cv2.connectedComponents((dark < maybe).astype(np.uint8), connectivity=8)
    keep = np.bincount(labels[dark < sure], minlength=n) >= min_sure_pixels
    keep[0] = False
    mask = keep[labels].astype(np.uint8) * 255
    mask = cv2.GaussianBlur(cv2.dilate(mask, np.ones((3, 3), np.uint8)), (0, 0), 0.8)
    alpha = cv2.merge([mask] * 3)
    return cv2.add(cv2.multiply(levels(flat, 70, 225), alpha, scale=1 / 255), cv2.bitwise_not(alpha))


if __name__ == "__main__":
    image = cv2.imread(sys.argv[1])
    if image is None:
        sys.exit("Could not read " + sys.argv[1])
    flat = cv2.divide(image, background(image), scale=255)
    mode = sys.argv[3] if len(sys.argv) > 3 else "clean"
    cv2.imwrite(sys.argv[2], gentle(flat) if mode == "gentle" else clean(flat))
