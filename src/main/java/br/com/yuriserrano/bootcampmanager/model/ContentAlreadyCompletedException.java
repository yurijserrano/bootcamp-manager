package br.com.yuriserrano.bootcampmanager.model;

import java.io.Serial;

/** Indicates that the enrollment already has a completion for the content. */
public final class ContentAlreadyCompletedException extends IllegalStateException {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Creates an exception for a repeated content completion. */
    public ContentAlreadyCompletedException() {
        super("Content is already completed");
    }
}
