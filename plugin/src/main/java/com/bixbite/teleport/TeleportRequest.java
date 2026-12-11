package com.bixbite.teleport;

import java.util.UUID;

/** Demande en attente. here = false : le demandeur va chez la cible (/tpa) ; true : la cible vient (/tpahere). */
record TeleportRequest(UUID requester, boolean here, long expiresAt) {
}
