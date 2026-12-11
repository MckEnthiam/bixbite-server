package com.bixbite.auth;

/**
 * Compte de connexion d'un pseudo (fichier auth.json, clé = pseudo en minuscules) : pseudo exact, mot de passe haché
 * (PBKDF2-SHA256, sel aléatoire), dernière IP et dernière connexion (session). Jamais le mot de passe en clair.
 */
final class AuthAccount {

    String name;
    String salt;
    String hash;
    int iterations;
    long registeredAt;
    String lastIp;
    long lastLogin;

    AuthAccount() {
    }

    AuthAccount(String name, PasswordHasher.Hashed hashed) {
        this.name = name;
        this.salt = hashed.salt();
        this.hash = hashed.hash();
        this.iterations = hashed.iterations();
        this.registeredAt = System.currentTimeMillis();
    }
}
