package com.bixbite.menu;

import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/** Menu paginé réutilisable (6 rangées : 45 slots de contenu + rangée de navigation). */
public abstract class PaginatedMenu<T> extends Menu {

    public static final int PAGE_SIZE = 45;

    private final Player player;
    private final List<T> items;
    private final Function<T, Button> buttonConverter;
    private final Consumer<Player> onBack;
    private int page = 0;

    protected PaginatedMenu(Component title, Player player, List<T> items,
                            Function<T, Button> buttonConverter, Consumer<Player> onBack) {
        super(title, 6);
        this.player = Objects.requireNonNull(player, "player");
        this.items = items != null ? List.copyOf(items) : List.of();
        this.buttonConverter = Objects.requireNonNull(buttonConverter, "buttonConverter");
        this.onBack = onBack;
    }

    @Override
    protected void build() {
        // Nettoyage complet
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }

        int totalPages = Math.max(1, (int) Math.ceil((double) items.size() / PAGE_SIZE));
        if (page >= totalPages) {
            page = totalPages - 1;
        }

        int startIndex = page * PAGE_SIZE;
        int endIndex = Math.min(startIndex + PAGE_SIZE, items.size());

        for (int i = startIndex; i < endIndex; i++) {
            int slot = i - startIndex;
            T item = items.get(i);
            Button btn = buttonConverter.apply(item);
            if (btn != null) {
                set(slot, btn);
            }
        }

        // Navigation (dernière rangée : slots 45 à 53)
        // Page précédente
        if (page > 0) {
            set(45, new Button(
                    Items.named(Material.ARROW, Component.text("Page précédente (" + page + "/" + totalPages + ")", NamedTextColor.YELLOW)),
                    event -> {
                        page--;
                        open(player);
                    }
            ));
        }

        // Bouton Retour
        if (onBack != null) {
            set(49, new Button(
                    Items.named(Material.BARRIER, Component.text("Retour", NamedTextColor.RED)),
                    event -> onBack.accept(player)
            ));
        }

        // Page suivante
        if (page < totalPages - 1) {
            set(53, new Button(
                    Items.named(Material.ARROW, Component.text("Page suivante (" + (page + 2) + "/" + totalPages + ")", NamedTextColor.YELLOW)),
                    event -> {
                        page++;
                        open(player);
                    }
            ));
        }
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }
}
