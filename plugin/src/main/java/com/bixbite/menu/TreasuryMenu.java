package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.economy.Currency;
import com.bixbite.model.Faction;
import com.bixbite.model.Role;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Menu de gestion du trésor de faction : consultation, dépôt et retrait atomique.
 */
public final class TreasuryMenu extends Menu {

    private final Player player;
    private final Faction faction;
    private final Runnable backAction;

    public TreasuryMenu(Player player, Faction faction, Runnable backAction) {
        super(Component.text("Trésor - " + faction.displayName(), NamedTextColor.DARK_RED), 5);
        this.player = player;
        this.faction = faction;
        this.backAction = backAction;
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }

        BixbitePlugin plugin = BixbitePlugin.getInstance();
        Currency currency = plugin.getCurrency();
        Role role = plugin.getFactionManager().getRoleOf(player.getUniqueId());

        long balance = faction.bixbiteBalance();
        long minPoints = plugin.getWeekManager() != null ? plugin.getWeekManager().getActiveMinPoints() : 1L;
        int activeCount = faction.activeMemberCount(minPoints);

        double coeff = plugin.getConfig().getDouble("economy.gain-coefficient", 0.1);
        double exponent = plugin.getConfig().getDouble("economy.size-exponent", 0.5);
        long estimatedGain = 0L;
        if (faction.weeklyPoints() > 0 && activeCount > 0) {
            estimatedGain = Math.max(0L, Math.round(faction.weeklyPoints() * coeff * Math.pow(activeCount, exponent)));
        }

        // Slot 13 : Récapitulatif du Trésor
        List<Component> summaryLore = new ArrayList<>();
        summaryLore.add(Component.text("Solde actuel : ", NamedTextColor.GRAY)
                .append(Component.text(balance + " ⛃", NamedTextColor.RED)));
        summaryLore.add(Component.text("Membres actifs : ", NamedTextColor.GRAY)
                .append(Component.text(activeCount + " / " + faction.memberCount(), NamedTextColor.AQUA)));
        summaryLore.add(Component.text("Gain estimé cette semaine : ", NamedTextColor.GRAY)
                .append(Component.text(estimatedGain + " ⛃", NamedTextColor.YELLOW)));
        summaryLore.add(Component.empty());
        summaryLore.add(Component.text("Dans votre inventaire : " + currency.count(player) + " ⛃", NamedTextColor.GOLD));

        set(13, Button.decoration(
                Items.named(Material.CHEST, Component.text("État du Trésor", NamedTextColor.GOLD), summaryLore)
        ));

        // Section DÉPÔT (accessible à tous les membres)
        set(20, makeDepositButton(1, currency));
        set(21, makeDepositButton(16, currency));
        set(22, makeDepositButton(64, currency));
        set(23, makeDepositAllButton(currency));

        // Section RETRAIT (Chef et Officiers)
        boolean canWithdraw = role != null && role.isAtLeast(Role.OFFICER);
        set(29, makeWithdrawButton(1, currency, canWithdraw));
        set(30, makeWithdrawButton(16, currency, canWithdraw));
        set(31, makeWithdrawButton(64, currency, canWithdraw));

        // Retour
        set(40, new Button(
                Items.named(Material.ARROW, Component.text("◀ Retour", NamedTextColor.GRAY)),
                event -> {
                    if (backAction != null) {
                        backAction.run();
                    } else {
                        player.closeInventory();
                    }
                }
        ));
    }

    private Button makeDepositButton(int amount, Currency currency) {
        return new Button(
                Items.named(Material.EMERALD,
                        Component.text("Déposer " + amount + " ⛃", NamedTextColor.GREEN),
                        Component.text("Transférer depuis votre inventaire", NamedTextColor.GRAY),
                        Component.empty(),
                        Component.text("▶ Cliquez pour déposer", NamedTextColor.YELLOW)),
                event -> handleDeposit(amount, currency)
        );
    }

    private Button makeDepositAllButton(Currency currency) {
        return new Button(
                Items.named(Material.HOPPER,
                        Component.text("Tout déposer", NamedTextColor.GREEN),
                        Component.text("Déposer tous les Bixbites de votre inventaire", NamedTextColor.GRAY),
                        Component.empty(),
                        Component.text("▶ Cliquez pour tout déposer", NamedTextColor.YELLOW)),
                event -> {
                    int count = currency.count(player);
                    if (count <= 0) {
                        player.sendMessage(Component.text("Vous n'avez aucun Bixbite dans votre inventaire.", NamedTextColor.RED));
                        return;
                    }
                    handleDeposit(count, currency);
                }
        );
    }

    private void handleDeposit(int amount, Currency currency) {
        if (amount <= 0) return;
        if (currency.count(player) < amount) {
            player.sendMessage(Component.text("Vous n'avez pas assez de Bixbite dans votre inventaire (" + currency.count(player) + " trouvé).", NamedTextColor.RED));
            return;
        }

        if (currency.take(player, amount)) {
            faction.addBixbite(amount);
            player.sendMessage(Component.text("Vous avez déposé " + amount + " Bixbite(s) dans le trésor.", NamedTextColor.GREEN));

            BixbitePlugin plugin = BixbitePlugin.getInstance();
            plugin.getJsonStorage().saveAsynchronously(plugin.getFactionManager().createSnapshot());
            plugin.getSidebarManager().update(player);
            build(); // Rafraîchit l'affichage
        }
    }

    private Button makeWithdrawButton(int amount, Currency currency, boolean canWithdraw) {
        if (!canWithdraw) {
            return Button.decoration(
                    Items.named(Material.BARRIER,
                            Component.text("Retirer " + amount + " ⛃", NamedTextColor.DARK_GRAY),
                            Component.text("Réservé au Chef et aux Officiers", NamedTextColor.RED))
            );
        }

        return new Button(
                Items.named(Material.DISPENSER,
                        Component.text("Retirer " + amount + " ⛃", NamedTextColor.GOLD),
                        Component.text("Prélever du trésor vers votre inventaire", NamedTextColor.GRAY),
                        Component.empty(),
                        Component.text("▶ Cliquez pour retirer", NamedTextColor.YELLOW)),
                event -> handleWithdraw(amount, currency)
        );
    }

    private void handleWithdraw(int amount, Currency currency) {
        if (amount <= 0) return;

        // 1. Vérification permission serveur
        BixbitePlugin plugin = BixbitePlugin.getInstance();
        Role role = plugin.getFactionManager().getRoleOf(player.getUniqueId());
        if (role == null || !role.isAtLeast(Role.OFFICER)) {
            player.sendMessage(Component.text("Action réservée au Chef et aux Officiers de la faction.", NamedTextColor.RED));
            return;
        }

        // 2. Vérification solde
        if (faction.bixbiteBalance() < amount) {
            player.sendMessage(Component.text("Le trésor ne contient pas assez de Bixbites (solde : " + faction.bixbiteBalance() + " ⛃).", NamedTextColor.RED));
            return;
        }

        // 3. Vérification de place dans l'inventaire (atomicité)
        if (!currency.canFit(player, amount)) {
            player.sendMessage(Component.text("Votre inventaire est trop plein pour recevoir ce montant !", NamedTextColor.RED));
            return;
        }

        // 4. Débit et don
        faction.addBixbite(-amount);
        boolean given = currency.give(player, amount);
        if (!given) {
            // Sécurité absolue en cas d'imprévu
            faction.addBixbite(amount);
            player.sendMessage(Component.text("Erreur lors de la distribution des items.", NamedTextColor.RED));
            return;
        }

        player.sendMessage(Component.text("Vous avez retiré " + amount + " Bixbite(s) du trésor.", NamedTextColor.GREEN));
        plugin.getJsonStorage().saveAsynchronously(plugin.getFactionManager().createSnapshot());
        plugin.getSidebarManager().update(player);
        build();
    }
}
