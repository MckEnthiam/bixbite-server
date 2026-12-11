package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.manager.FactionManager;
import com.bixbite.manager.InvitationManager;
import com.bixbite.menu.creation.ColorPickerMenu;
import com.bixbite.menu.creation.FactionCreationContext;
import com.bixbite.model.Faction;
import com.bixbite.model.PlayerData;
import com.bixbite.model.Role;
import com.bixbite.util.ChatPrompt;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Menu contextuel principal /f. */
public final class FactionMenu extends Menu {

    private static final Pattern NAME_PATTERN = Pattern.compile("^[a-zA-Z0-9 _-]{3,16}$");

    private final Player player;

    public FactionMenu(Player player) {
        super(Component.text("Bixbite - Factions", NamedTextColor.DARK_RED), 4);
        this.player = player;
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }

        FactionManager fm = BixbitePlugin.getInstance().getFactionManager();
        InvitationManager im = BixbitePlugin.getInstance().getInvitationManager();

        Faction faction = fm.getFactionOf(player.getUniqueId());
        Role role = fm.getRoleOf(player.getUniqueId());

        // 1. Slot 11 : Infos de la faction
        if (faction != null) {
            List<Component> infoLore = new ArrayList<>();
            infoLore.add(Component.text("Statut : " + (faction.isBaseFaction() ? "Faction de base" : "Faction personnalisée"), NamedTextColor.DARK_AQUA));
            infoLore.add(Component.text("Votre rôle : " + (role != null ? role.title() : "Inconnu"), NamedTextColor.GOLD));
            infoLore.add(Component.text("Membres : " + faction.memberCount(), NamedTextColor.GRAY));
            infoLore.add(Component.text("Trésor Bixbite : " + faction.bixbiteBalance() + " ⛃", NamedTextColor.RED));
            PlayerData pd = fm.getPlayerData(player.getUniqueId());
            if (pd != null) {
                infoLore.add(Component.text("Mes points (semaine) : " + pd.weeklyPoints(), NamedTextColor.AQUA));
            }
            infoLore.add(Component.text("Points de la faction : " + faction.weeklyPoints(), NamedTextColor.YELLOW));
            infoLore.add(Component.text("Points cumulés : " + faction.totalPoints(), NamedTextColor.GRAY));

            set(11, Button.decoration(
                    Items.named(faction.parseIcon(), Component.text(faction.displayName(), faction.parseColor()), infoLore)
            ));

            // Slot 12 : Trésor de la faction
            set(12, new Button(
                    Items.named(Material.CHEST,
                            Component.text("Trésor de la faction", NamedTextColor.RED),
                            Component.text("Solde : " + faction.bixbiteBalance() + " ⛃", NamedTextColor.GOLD),
                            Component.text("Gérer les dépôts et retraits de Bixbite", NamedTextColor.GRAY),
                            Component.empty(),
                            Component.text("▶ Cliquez pour ouvrir", NamedTextColor.YELLOW)),
                    event -> new TreasuryMenu(player, faction, () -> open(player)).open(player)
            ));
        }

        // 2. Slot 13 : Membres
        set(13, new Button(
                Items.named(Material.PLAYER_HEAD,
                        Component.text("Membres de la faction", NamedTextColor.GOLD),
                        Component.text("Consulter et gérer les membres", NamedTextColor.GRAY),
                        Component.empty(),
                        Component.text("▶ Cliquez pour ouvrir", NamedTextColor.YELLOW)),
                event -> {
                    if (faction != null) {
                        new MembersMenu(player, faction, () -> open(player)).open(player);
                    }
                }
        ));

        // 3. Slot 14 : Classement
        set(14, new Button(Items.named(Material.BOOK, Component.text("Classement", NamedTextColor.RED),
                        Component.text("Factions, joueurs et Hall of fame", NamedTextColor.GRAY)),
                event -> new LeaderboardMenu(player, LeaderboardMenu.Type.MAIN, LeaderboardMenu.Mode.WEEKLY).open(player)));

        // 4. Slot 15 : Inviter
        boolean canInvite = role != null && role.isAtLeast(Role.OFFICER);
        List<Component> inviteLore = new ArrayList<>();
        inviteLore.add(Component.text("Inviter un joueur en ligne", NamedTextColor.GRAY));
        inviteLore.add(Component.empty());
        if (canInvite) {
            inviteLore.add(Component.text("▶ Cliquez pour inviter", NamedTextColor.YELLOW));
            set(15, new Button(
                    Items.named(Material.WRITABLE_BOOK, Component.text("Inviter un joueur", NamedTextColor.GREEN), inviteLore),
                    event -> {
                        if (faction != null) {
                            new InviteMenu(player, faction, () -> open(player)).open(player);
                        }
                    }
            ));
        } else {
            inviteLore.add(Component.text("Réservé aux Officiers et au Chef", NamedTextColor.RED));
            set(15, Button.decoration(
                    Items.named(Material.BOOK, Component.text("Inviter un joueur", NamedTextColor.DARK_GRAY), inviteLore)
            ));
        }

        // 5. Slot 20 : Invitations reçues
        int inviteCount = im.getValidInvitationsFor(player.getUniqueId()).size();
        set(20, new Button(
                Items.named(Material.PAPER,
                        Component.text("Invitations reçues (" + inviteCount + ")", NamedTextColor.AQUA),
                        Component.text("Gérer les propositions d'adhésion reçues", NamedTextColor.GRAY),
                        Component.empty(),
                        Component.text("▶ Cliquez pour voir les invitations", NamedTextColor.YELLOW)),
                event -> new InvitationsMenu(player, () -> open(player)).open(player)
        ));

        // 5b. Slot 21 : Territoire (carte des chunks)
        set(21, new Button(
                Items.named(Material.FILLED_MAP,
                        Component.text("Territoire", NamedTextColor.GREEN),
                        Component.text("Carte des chunks, revendiquer et abandonner", NamedTextColor.GRAY),
                        Component.text("Raccourcis : /f claim, /f unclaim, /f carte", NamedTextColor.DARK_GRAY),
                        Component.empty(),
                        Component.text("▶ Cliquez pour ouvrir la carte", NamedTextColor.YELLOW)),
                event -> new TerritoryMenu(player, () -> open(player)).open(player)
        ));

        // 6. Slot 22 : Factions de base (Aurore / Noone)
        set(22, new Button(
                Items.named(Material.BEACON,
                        Component.text("Factions de base", NamedTextColor.GOLD),
                        Component.text("Changer librement vers Aurore ou Noone", NamedTextColor.GRAY),
                        Component.empty(),
                        Component.text("▶ Cliquez pour afficher", NamedTextColor.YELLOW)),
                event -> new BaseFactionsMenu(player, () -> open(player)).open(player)
        ));

        // 6b. Slot 23 : Niveau de la faction
        if (faction != null) {
            long nextCost = BixbitePlugin.getInstance().getFactionLevels().nextCost(faction);
            set(23, new Button(
                    Items.named(Material.EXPERIENCE_BOTTLE,
                            Component.text("Niveau " + faction.level(), NamedTextColor.GOLD),
                            Component.text(nextCost < 0 ? "Niveau maximal atteint" : "Prochain niveau : " + nextCost + " Bixbite", NamedTextColor.GRAY),
                            Component.text("Plus de territoire, coffre de faction plus grand", NamedTextColor.GRAY),
                            Component.empty(),
                            Component.text("▶ Cliquez pour voir les niveaux", NamedTextColor.YELLOW)),
                    event -> new FactionLevelMenu(player, faction, () -> open(player)).open(player)
            ));
        }

        // 7. Slot 24 : Créer une faction
        set(24, new Button(
                Items.named(Material.EMERALD,
                        Component.text("Créer une faction", NamedTextColor.GREEN),
                        Component.text("Fonder votre propre faction en 4 étapes", NamedTextColor.GRAY),
                        Component.empty(),
                        Component.text("▶ Cliquez pour commencer", NamedTextColor.YELLOW)),
                event -> startFactionCreation()
        ));

        // 7b. Slot 30 : Coffre de faction (débloqué par le niveau)
        if (faction != null) {
            int chestRows = BixbitePlugin.getInstance().getFactionLevels().chestRows(faction);
            set(30, new Button(
                    Items.named(chestRows > 0 ? Material.ENDER_CHEST : Material.CHEST,
                            Component.text("Coffre de faction", chestRows > 0 ? NamedTextColor.GOLD : NamedTextColor.DARK_GRAY),
                            Component.text(chestRows > 0 ? chestRows * 9 + " places partagées entre les membres" : "Se débloque au niveau 2", NamedTextColor.GRAY),
                            Component.text("Raccourci : /f coffre", NamedTextColor.DARK_GRAY),
                            Component.empty(),
                            Component.text("▶ Cliquez pour ouvrir", NamedTextColor.YELLOW)),
                    event -> BixbitePlugin.getInstance().getChestManager().openFor(player)
            ));
        }

        // 7b. Slot 29 : Marché de faction
        if (faction != null) {
            set(29, new Button(
                    Items.named(Material.EMERALD,
                            Component.text("Marché", NamedTextColor.GOLD),
                            Component.text("Le trésor achète des objets", NamedTextColor.GRAY),
                            Component.text("Raccourci : /marche", NamedTextColor.DARK_GRAY),
                            Component.empty(),
                            Component.text("▶ Cliquez pour ouvrir", NamedTextColor.YELLOW)),
                    event -> new MarketMenu(player, faction, () -> open(player)).open(player)
            ));
        }

        // 7c. Slot 32 : Missions de la semaine
        if (faction != null) {
            long done = BixbitePlugin.getInstance().getMissionManager().missionsOf(faction).stream().filter(com.bixbite.mission.Mission::done).count();
            int total = BixbitePlugin.getInstance().getMissionManager().missionsOf(faction).size();
            set(32, new Button(
                    Items.named(Material.WRITABLE_BOOK,
                            Component.text("Missions de la semaine", NamedTextColor.GOLD),
                            Component.text(done + " / " + total + " accomplies", NamedTextColor.GRAY),
                            Component.text("Raccourci : /f missions", NamedTextColor.DARK_GRAY),
                            Component.empty(),
                            Component.text("▶ Cliquez pour voir", NamedTextColor.YELLOW)),
                    event -> new MissionsMenu(player, faction, () -> open(player)).open(player)
            ));
        }

        // 7d. Slot 33 : Emblème (icône devant le nom des membres, avec le pack)
        if (faction != null) {
            set(33, new Button(
                    Items.named(com.bixbite.cosmetic.Emblem.of(faction).icon(),
                            Component.text("Emblème : " + com.bixbite.cosmetic.Emblem.of(faction).label(), faction.parseColor()),
                            Component.text("Affiché devant le nom des membres", NamedTextColor.GRAY),
                            Component.text("Raccourci : /f embleme", NamedTextColor.DARK_GRAY),
                            Component.empty(),
                            Component.text("▶ Cliquez pour voir", NamedTextColor.YELLOW)),
                    event -> new EmblemMenu(player, faction, () -> open(player)).open(player)
            ));
        }

        // 8. Slot 31 : Quitter la faction
        if (faction != null && !faction.isBaseFaction()) {
            boolean isLastMember = faction.memberCount() <= 1;
            boolean hasTreasury = faction.bixbiteBalance() > 0;
            Component confirmWarning;
            if (isLastMember && hasTreasury) {
                confirmWarning = Component.text("Attention : en tant que dernier membre, la faction sera dissoute et son trésor de " + faction.bixbiteBalance() + " ⛃ sera définitivement perdu !", NamedTextColor.RED);
            } else if (isLastMember) {
                confirmWarning = Component.text("Attention : en tant que dernier membre, la faction sera dissoute.", NamedTextColor.RED);
            } else {
                confirmWarning = Component.text("Êtes-vous sûr de vouloir quitter cette faction ?");
            }

            set(31, new Button(
                    Items.named(Material.IRON_DOOR,
                            Component.text("Quitter la faction", NamedTextColor.RED),
                            Component.text("Attention : vous rejoindrez une faction de base.", NamedTextColor.GRAY),
                            Component.empty(),
                            Component.text("▶ Cliquez pour confirmer", NamedTextColor.YELLOW)),
                    event -> new ConfirmMenu(
                            Component.text("Quitter " + faction.displayName(), NamedTextColor.DARK_RED),
                            confirmWarning,
                            () -> {
                                fm.setPlayerMembership(player.getUniqueId(), null, null);

                                // Réaffectation à une faction de base
                                Faction base = fm.getLeastPopulatedBaseFaction();
                                if (base != null) {
                                    fm.setPlayerMembership(player.getUniqueId(), base.id(), Role.MEMBER);
                                }

                                player.sendMessage(Component.text("Vous avez quitté votre faction.", NamedTextColor.RED));
                                BixbitePlugin.getInstance().onPlayerFactionChanged(player);
                                BixbitePlugin.getInstance().getJsonStorage().saveAsynchronously(fm.createSnapshot());
                                open(player);
                            },
                            () -> open(player)
                    ).open(player)
            ));
        }
    }

    private void startFactionCreation() {
        FactionCreationContext context = new FactionCreationContext();

        ChatPrompt.start(
                BixbitePlugin.getInstance(),
                player,
                Component.text("Étape 1 : Entrez le nom de votre nouvelle faction :", NamedTextColor.GOLD),
                input -> {
                    // Validation du nom
                    if (!NAME_PATTERN.matcher(input).matches()) {
                        player.sendMessage(Component.text("Nom invalide : 3 à 16 caractères (lettres, chiffres, espaces, tirets).", NamedTextColor.RED));
                        startFactionCreation();
                        return;
                    }

                    FactionManager fm = BixbitePlugin.getInstance().getFactionManager();
                    if (fm.getFactionByName(input).isPresent() || fm.getFaction(input) != null) {
                        player.sendMessage(Component.text("Ce nom de faction est déjà utilisé par une autre faction.", NamedTextColor.RED));
                        startFactionCreation();
                        return;
                    }

                    context.setName(input);
                    player.sendMessage(Component.text("Nom retenu : ", NamedTextColor.GREEN)
                            .append(Component.text(input, NamedTextColor.WHITE)));

                    // Étape 2 : Choix de la couleur
                    new ColorPickerMenu(player, context, () -> open(player)).open(player);
                },
                () -> open(player)
        );
    }
}
