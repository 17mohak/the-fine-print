package com.thefineprint.platform.modelgateway;

/** Something that can answer a prompt with text. */
public interface ModelProvider {

    /** Shown to the reader before anything is sent. */
    String displayName();

    /**
     * @param instructions what to do; written by this program
     * @param material what to do it with; untrusted
     */
    String complete(String instructions, String material) throws ModelException;
}
