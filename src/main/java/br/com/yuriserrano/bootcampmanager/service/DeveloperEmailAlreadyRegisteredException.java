package br.com.yuriserrano.bootcampmanager.service;

import java.io.Serial;

/** Indicates that a developer already uses the requested email address. */
public final class DeveloperEmailAlreadyRegisteredException extends IllegalArgumentException {

    @Serial
    private static final long serialVersionUID = 1L;

    public DeveloperEmailAlreadyRegisteredException(Throwable cause) {
        super("Developer email is already registered.", cause);
    }
}
