package com.example.funnychicken;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class FunnyMobs implements ModInitializer {
    // false = звери ругаются без мата
    private static final boolean PROFANITY = true;
    private static final int COOLDOWN_TICKS = 60;

    private static final Random RNG = new Random();
    private static final Map<UUID, Long> LAST_USE = new HashMap<>();

    // ---- простой планировщик отложенных действий ----
    private static class Task {
        int ticks;
        final Runnable action;
        Task(int ticks, Runnable action) { this.ticks = ticks; this.action = action; }
    }
    private static final List<Task> TASKS = new ArrayList<>();

    private static void later(int ticks, Runnable r) { TASKS.add(new Task(ticks, r)); }

    // ---- фразы ----
    private static final String[] HORSE_WHIP = PROFANITY
        ? new String[]{"Получай, ***!", "Это тебе за морковку, которой не было!", "Ах ты ж б***ь, а ну стоять!", "Я тебе покажу, кто тут наездник!"}
        : new String[]{"Получай, негодяй!", "Это тебе за морковку, которой не было!", "Ах ты ж, а ну стоять!", "Я тебе покажу, кто тут наездник!"};
    private static final String[] COW = PROFANITY
        ? new String[]{"Муу... отвали, ***!", "Я тебе не доилка, придурок!", "Иди в ж*** со своими ручонками!"}
        : new String[]{"Муу... отвали, чудак!", "Я тебе не доилка, придурок!", "Иди отсюда со своими ручонками!"};
    private static final String[] PIG = PROFANITY
        ? new String[]{"Хрю, чтоб тебя! Получи!", "Ты на кого руку поднял, ***?!", "Это не я, это ты так пахнешь!"}
        : new String[]{"Хрю, чтоб тебя! Получи!", "Ты на кого руку поднял?!", "Это не я, это ты так пахнешь!"};
    private static final String[] SHEEP = {
        "Бееее! Я теперь модная!", "Поменяла цвет, а тебе не к лицу.", "Эту шерсть я никому не отдам!"};
    private static final String[] WOLF = PROFANITY
        ? new String[]{"Р-р-р, пошёл на***, двуногий!", "Кость возьми и отвали, ***!", "Я волк, а не собачка, ***!"}
        : new String[]{"Р-р-р, пошёл прочь, двуногий!", "Кость возьми и отвали!", "Я волк, а не собачка!"};
    private static final String[] CAT = {
        "Ты мой раб. Приношу дань.", "Мяу. (перевод: убейся)", "Я тебя терплю, пока в миске есть корм."};
    private static final String[] RABBIT = PROFANITY
        ? new String[]{"Ты не Ловец, ***! Держи прыгучесть!", "Не трогай, у меня лапка счастливая!"}
        : new String[]{"Ты не Ловец! Держи прыгучесть!", "Не трогай, у меня лапка счастливая!"};
    private static final String[] VILLAGER = {
        "Хмммм.", "Хмммм! Герой, ага, как же.", "Хмм-хмм? (Это был комплимент.)"};
    private static final String[] CREEPER = {
        "Ссссспасибо за обнимашки. Держи печеньку.", "Я не буду взрываться. Сегодня.", "Ты первый, кто не убежал..."};

    private static String pick(String[] a) { return a[RNG.nextInt(a.length)]; }

    private static void say(Player p, String who, String text) {
        p.displayClientMessage(Component.literal("<" + who + "> " + text), false);
    }

    private static void effect(Player p, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> e,
                               int seconds, int amp) {
        p.addEffect(new MobEffectInstance(e, seconds * 20, amp));
    }

    @Override
    public void onInitialize() {
        System.out.println("[FunnyMobs] мод загружен!");

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (Task t : new ArrayList<>(TASKS)) {
                if (--t.ticks <= 0) {
                    TASKS.remove(t);
                    t.action.run();
                }
            }
        });

        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() || hand != InteractionHand.MAIN_HAND
                    || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) {
                return InteractionResult.PASS;
            }

            long now = level.getGameTime();
            Long last = LAST_USE.get(player.getUUID());
            if (last != null && now - last < COOLDOWN_TICKS) return InteractionResult.PASS;

            boolean handled = true;
            if (entity instanceof AbstractHorse horse) whip(player, horse);
            else if (entity instanceof Cow cow) cow(player, cow);
            else if (entity instanceof Pig pig) pig(player, pig);
            else if (entity instanceof Sheep sheep) sheep(player, sheep);
            else if (entity instanceof Wolf wolf) wolf(player, wolf);
            else if (entity instanceof Cat cat) cat(player, cat);
            else if (entity instanceof Rabbit rabbit) rabbit(player, rabbit);
            else if (entity instanceof Villager villager) villager(player, villager);
            else if (entity instanceof Creeper creeper) creeper(player, creeper);
            else handled = false;

            if (!handled) return InteractionResult.PASS;
            LAST_USE.put(player.getUUID(), now);
            return InteractionResult.SUCCESS;
        });
    }

    // ================= ЛОШАДЬ С ХЛЫСТОМ =================
    private static void whip(Player player, AbstractHorse horse) {
        String name = "Лошадь";
        ServerLevel level = (ServerLevel) horse.level();
        say(player, name, "Ну всё. Я доставала хлыст не для красоты.");
        level.playSound(null, horse.blockPosition(), SoundEvents.HORSE_ANGRY, SoundSource.NEUTRAL, 1f, 1f);

        for (int i = 1; i <= 4; i++) {
            final int lash = i;
            later(i * 12, () -> {
                if (!player.isAlive() || !horse.isAlive()) return;
                level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                        SoundSource.PLAYERS, 1f, 0.6f);
                level.playSound(null, horse.blockPosition(), SoundEvents.HORSE_ANGRY,
                        SoundSource.NEUTRAL, 0.6f, 1.2f);
                level.sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1.0, player.getZ(),
                        12, 0.3, 0.4, 0.3, 0.1);
                if (player.getHealth() > 4.0f) {
                    player.hurt(level.damageSources().generic(), 1.0f);
                }
                player.push(0, 0.35, 0);
                player.hurtMarked = true;
                say(player, name, pick(HORSE_WHIP) + " (" + lash + "/4)");
            });
        }
        later(60, () -> say(player, name, "Вот теперь сразу видно, что ты усвоил урок."));
    }

    // ================= ОСТАЛЬНЫЕ МОБЫ =================
    private static void cow(Player p, Cow cow) {
        say(p, "Корова", pick(COW));
        effect(p, MobEffects.LUCK, 60, 0);
        effect(p, MobEffects.CONFUSION, 5, 0);
        say(p, "Корова", "Молоко было просроченное. Удачи.");
    }

    private static void pig(Player p, Pig pig) {
        say(p, "Свинья", pick(PIG));
        effect(p, MobEffects.CONFUSION, 8, 0);
        effect(p, MobEffects.HUNGER, 10, 1);
        pig.spawnAtLocation(new ItemStack(Items.PORKCHOP));
        ((ServerLevel) pig.level()).sendParticles(ParticleTypes.SMOKE,
                pig.getX(), pig.getY() + 0.5, pig.getZ(), 20, 0.4, 0.3, 0.4, 0.02);
    }

    private static void sheep(Player p, Sheep sheep) {
        say(p, "Овца", pick(SHEEP));
        DyeColor[] colors = DyeColor.values();
        sheep.setColor(colors[RNG.nextInt(colors.length)]);
        effect(p, MobEffects.NIGHT_VISION, 60, 0);
    }

    private static void wolf(Player p, Wolf wolf) {
        say(p, "Волк", pick(WOLF));
        wolf.spawnAtLocation(new ItemStack(Items.BONE));
        effect(p, MobEffects.DAMAGE_BOOST, 30, 0);
    }

    private static void cat(Player p, Cat cat) {
        say(p, "Кошка", pick(CAT));
        cat.spawnAtLocation(new ItemStack(RNG.nextBoolean() ? Items.ROTTEN_FLESH : Items.COD));
        effect(p, MobEffects.WEAKNESS, 10, 0);
    }

    private static void rabbit(Player p, Rabbit rabbit) {
        say(p, "Кролик", pick(RABBIT));
        effect(p, MobEffects.JUMP, 30, 2);
        if (RNG.nextInt(10) == 0) rabbit.spawnAtLocation(new ItemStack(Items.RABBIT_FOOT));
    }

    private static void villager(Player p, Villager v) {
        say(p, "Житель", pick(VILLAGER));
        effect(p, MobEffects.HERO_OF_THE_VILLAGE, 30, 0);
        ((ServerLevel) v.level()).sendParticles(ParticleTypes.ANGRY_VILLAGER,
                v.getX(), v.getY() + 2.0, v.getZ(), 5, 0.3, 0.2, 0.3, 0.0);
    }

    private static void creeper(Player p, Creeper c) {
        say(p, "Крипер", pick(CREEPER));
        c.spawnAtLocation(new ItemStack(Items.COOKIE));
        effect(p, MobEffects.DAMAGE_RESISTANCE, 30, 0);
        ((ServerLevel) c.level()).sendParticles(ParticleTypes.HEART,
                c.getX(), c.getY() + 1.5, c.getZ(), 8, 0.4, 0.4, 0.4, 0.02);
    }
}
