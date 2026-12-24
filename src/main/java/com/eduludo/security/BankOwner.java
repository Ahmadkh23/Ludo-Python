package com.eduludo.security;

/**
 * The protected data that belongs to the admin (the question bank). It remembers which admin owns it, so deleting
 * the password file does not let someone set a new password over the existing questions.
 */
public interface BankOwner {

    /** The id of the admin who owns the data, or null if no admin has been set up for it. */
    String owner();

    void setOwner(String ownerId);
}
