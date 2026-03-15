package me.mrfilrez.randomitem;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class SharedSyncTask extends BukkitRunnable {
    private final RandomItemHunt plugin;
    private final Map<UUID, ItemStack[]> lastInv = new HashMap<>();
    private final Map<UUID, Double> lastHp = new HashMap<>();
    private final Map<UUID, Integer> lastFood = new HashMap<>();

    public SharedSyncTask(RandomItemHunt plugin) {
        this.plugin = plugin;
    }

    private ItemStack clone(ItemStack item) {
        return item == null ? null : item.clone();
    }

    private ItemStack[] cloneArray(ItemStack[] arr) {
        ItemStack[] cloned = new ItemStack[arr.length];
        for (int i = 0; i < arr.length; i++) {
            cloned[i] = clone(arr[i]);
        }
        return cloned;
    }

    private boolean equals(ItemStack a, ItemStack b) {
        return Objects.equals(a, b);
    }

    @Override
    public void run() {
        if (!plugin.isActive() || !plugin.isSharedMode())
            return;

        for (List<Player> team : plugin.getTeams()) {
            if (team.size() < 2)
                continue;
            Player p1 = team.get(0);
            Player p2 = team.get(1);
            if (!p1.isOnline() || !p2.isOnline())
                continue;
            if (p1.isDead() || p2.isDead())
                continue;

            UUID tId = p1.getUniqueId();

            ItemStack[] curr1 = p1.getInventory().getContents();
            ItemStack[] curr2 = p2.getInventory().getContents();
            ItemStack[] prev = lastInv.get(tId);

            if (prev == null) {
                lastInv.put(tId, cloneArray(curr1));
                continue;
            }

            boolean updated = false;

            for (int i = 0; i < curr1.length; i++) {
                ItemStack it1 = curr1[i];
                ItemStack it2 = curr2[i];
                ItemStack pr = prev[i];

                boolean c1 = !equals(it1, pr);
                boolean c2 = !equals(it2, pr);

                if (c1 && !c2) {
                    p2.getInventory().setItem(i, clone(it1));
                    prev[i] = clone(it1);
                    updated = true;
                } else if (c2 && !c1) {
                    p1.getInventory().setItem(i, clone(it2));
                    prev[i] = clone(it2);
                    updated = true;
                } else if (c1 && c2) {
                    p2.getInventory().setItem(i, clone(it1));
                    prev[i] = clone(it1);
                    updated = true;
                }
            }

            if (updated) {
                lastInv.put(tId, prev);
            }

            // Health Sync
            double hp1 = p1.getHealth();
            double hp2 = p2.getHealth();
            Double prevHp = lastHp.getOrDefault(tId, 20.0);

            if (hp1 != prevHp && hp2 == prevHp) {
                p2.setHealth(hp1);
                lastHp.put(tId, hp1);
            } else if (hp2 != prevHp && hp1 == prevHp) {
                p1.setHealth(hp2);
                lastHp.put(tId, hp2);
            } else if (hp1 != prevHp && hp2 != prevHp) {
                p2.setHealth(hp1);
                lastHp.put(tId, hp1);
            }

            // Food Sync
            int fd1 = p1.getFoodLevel();
            int fd2 = p2.getFoodLevel();
            Integer prevFd = lastFood.getOrDefault(tId, 20);

            if (fd1 != prevFd && fd2 == prevFd) {
                p2.setFoodLevel(fd1);
                lastFood.put(tId, fd1);
            } else if (fd2 != prevFd && fd1 == prevFd) {
                p1.setFoodLevel(fd2);
                lastFood.put(tId, fd2);
            } else if (fd1 != prevFd && fd2 != prevFd) {
                p2.setFoodLevel(fd1);
                lastFood.put(tId, fd1);
            }
        }
    }
}
