package com.thefineprint.core.api.analysis;

/**
 * A subject a reader would expect, which could not be established from the document.
 *
 * @param why what is unknown and what that does and does not mean
 * @param whereToLook which paper or person would settle it
 */
public record MissingTopic(String id, String title, String why, String whereToLook) {
}
