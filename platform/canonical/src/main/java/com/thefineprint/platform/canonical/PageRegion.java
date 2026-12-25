package com.thefineprint.platform.canonical;

/** A rectangle on a page, in PDF points from the top-left corner. */
public record PageRegion(int page, float x0, float y0, float x1, float y1) {
}
