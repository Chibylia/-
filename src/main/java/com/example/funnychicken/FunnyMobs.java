package com.example.funnychicken;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.Turtle;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class FunnyMobs implements ModInitializer {
    private static final int USE_COOLDOWN = 60;   // 3 секунды между ПКМ
    private static final int HIT_COOLDOWN = 20;   // 1 секунда между ударами
    private static final double RARE_CHANCE = 0.3; // шанс на ПКМ у лошади и жителя

    private static final Random RNG = new Random();
    private static final Map<UUID, Long> LAST_USE = new HashMap<>();
    private static final Map<UUID, Long> LAST_HIT = new HashMap<>();

    // ---------- планировщик отложенных действий ----------
    private static class Task {
        int ticks;
        final Runnable action;
        Task(int ticks, Runnable action) { this.ticks = ticks; this.action = action; }
    }
    private static final List<Task> TASKS = new ArrayList<>();
    private static void later(int ticks, Runnable r) { TASKS.add(new Task(ticks, r)); }

    // ---------- описание реакций ----------
    private record Reaction(Class<? extends Entity> type, String name, String[] use, String[] hit,
                            Holder<MobEffect> useEffect, int useSec, int useAmp,
                            Holder<MobEffect> hitEffect, int hitSec, int hitAmp, Item drop) {}

    private static final List<Reaction> REACTIONS = new ArrayList<>();

    private static String[] s(String... a) { return a; }

    private static void add(Class<? extends Entity> t, String name, String[] use, String[] hit,
                            Holder<MobEffect> ue, int us, int ua,
                            Holder<MobEffect> he, int hs, int ha, Item drop) {
        REACTIONS.add(new Reaction(t, name, use, hit, ue, us, ua, he, hs, ha, drop));
    }

    static {
        add(Cow.class, "Корова",
            s("Муу, убери свои ручонки, сука!", "Я тебе не доилка, ебаный ты фермер!", "Иди нахуй со своим ведром!"),
            s("Ты чё, охуел бить корову?!", "Муу, блядь, больно же!", "Я тебя в бургер превращу, понял?!"),
            MobEffects.LUCK, 60, 0, MobEffects.CONFUSION, 8, 0, null);
        add(Pig.class, "Кабильджон",
            s("КАБИЛЬДЖОН! Хрю-хрю, блядь!", "Я Кабильджон, а ты кто такой, нахуй?", "Хрю. Не лезь, я на мемах зарабатываю."),
            s("Ты ударил САМОГО Кабильджона?!", "Хрю, сука, я в тикток пожалуюсь!", "Кабильджон этого не забудет, хуесос!"),
            MobEffects.CONFUSION, 8, 0, MobEffects.HUNGER, 10, 1, Items.PORKCHOP);
        add(Sheep.class, "Овца",
            s("Беее! Я теперь модная, завидуй!", "Хули ты вылупился, шерсть не отдам.", "Поменяла цвет, а тебе всё равно не идёт."),
            s("Беее, ты охуел?!", "Я тебе сейчас отомщу, барашек недоделанный!", "Не бей, у меня справка!"),
            MobEffects.NIGHT_VISION, 60, 0, MobEffects.BLINDNESS, 5, 0, null);
        add(Wolf.class, "Волк",
            s("Р-р-р, пошёл нахуй, двуногий!", "Кость возьми и отвали, блядь!", "Я волк, а не собачка, ебать тебя в рот!"),
            s("Р-р-р, ты кого тронул, сука?!", "Щас порву, как тузик грелку!", "Ещё раз и я тебя съем, понял?!"),
            MobEffects.DAMAGE_BOOST, 30, 0, MobEffects.WEAKNESS, 15, 0, Items.BONE);
        add(Cat.class, "Кошка",
            s("Ты мой раб. Приношу дань, ничтожество.", "Мяу. (Перевод: иди нахуй)", "Я тебя терплю, пока в миске корм."),
            s("Мяу, блядь! Когти покажу!", "Ты охуел, кожаный мешок?!", "Я тебе нагажу в тапки, мразь."),
            MobEffects.WEAKNESS, 10, 0, MobEffects.MOVEMENT_SLOWDOWN, 8, 1, Items.COD);
        add(Rabbit.class, "Кролик",
            s("Ты не ловец, сука! Держи прыгучесть!", "Не трогай, у меня лапка счастливая, мудак.", "Я кролик, а не бургер!"),
            s("Ах ты пидорас... в смысле ПРЫГАЮ!", "Кусаюсь, блядь!", "Я тебе уши надеру!"),
            MobEffects.JUMP, 30, 2, MobEffects.UNLUCK, 20, 0, Items.RABBIT_FOOT);
        add(Villager.class, "Житель",
            s("Хмммм.", "Хмммм! Герой, ага, как же, хуила.", "Хмм-хмм? (Это был комплимент, мудила.)"),
            s("Хмммм, ты охуел?!", "Хмм! Я железного голема позову, сука!", "Хмммм. Цены вырастут вдвое."),
            MobEffects.HERO_OF_THE_VILLAGE, 30, 0, MobEffects.UNLUCK, 30, 0, Items.EMERALD);
        add(Creeper.class, "Крипер",
            s("Сссспасибо за обнимашки. Держи печеньку.", "Я не буду взрываться. Сегодня.", "Ты первый, кто не убежал, пиздец..."),
            s("Ссссс... ты ебанутый?!", "Я сейчас БАХНУ, блядь!", "Сссс, за что, сука?!"),
            MobEffects.DAMAGE_RESISTANCE, 30, 0, MobEffects.BLINDNESS, 4, 0, Items.COOKIE);
        add(Llama.class, "Лама",
            s("Тьфу на тебя, мудак!", "Я лама, а не твоя вьючная скотина, нахуй!", "Плююсь заранее!"),
            s("ТЬФУ, сука!", "Получи плевок, ублюдок!", "Ты ударил ламу? Ты труп."),
            MobEffects.DAMAGE_RESISTANCE, 20, 0, MobEffects.BLINDNESS, 6, 0, Items.LEAD);
        add(Skeleton.class, "Скелет",
            s("Я на костях сижу, как на трибуне. Привет, мясо.", "Не лезь, у меня кость шатается.", "Дай молока, а то остеопороз, блядь!"),
            s("Ты мне ребро сломал, сука!", "У меня и так всё болит, мудак!", "Я тебя из лука расстреляю, нахуй!"),
            MobEffects.DAMAGE_BOOST, 20, 0, MobEffects.WEAKNESS, 15, 0, Items.BONE);
        add(Zombie.class, "Зомби",
            s("Мозгиии... шучу, я веган.", "Аааргх, ты вкусно пахнешь, блядь!", "Я не гнилой, я выдержанный, понял?!"),
            s("Ты чё, ебанулся?!", "Аааргх, за что?! Я же друг!", "Мозги... твои... нахуй..."),
            MobEffects.HUNGER, 15, 1, MobEffects.POISON, 5, 0, Items.ROTTEN_FLESH);
        add(EnderMan.class, "Эндермен",
            s("Простите, пожалуйста. Не смотрите на меня.", "Извините, я стесняюсь...", "Я вообще-то интроверт, нахуй."),
            s("ТЫ ОХУЕЛ?! Я ТЕБЕ ЩАС ПИЗДЫ ДАМ!", "Я же вежливо просил!", "Бля, я на тебя обиделся."),
            MobEffects.LEVITATION, 3, 0, MobEffects.BLINDNESS, 6, 0, Items.ENDER_PEARL);
        add(Spider.class, "Паук",
            s("Эй, не топчи мою паутину, сука!", "Я восьминогий, а ты двуногий лох.", "Хочешь посмотреть на мои глаза? Там много глаз, блядь."),
            s("АРАХНОФОБИЯ ТЕБЕ В ЖОПУ!", "Ты кого бьёшь, мразь?!", "Паутиной обмотаю, мудила."),
            MobEffects.MOVEMENT_SPEED, 20, 1, MobEffects.MOVEMENT_SLOWDOWN, 8, 2, Items.STRING);
        add(IronGolem.class, "Железный голем",
            s("Я защитник деревни, а не мебель.", "Цветочек возьми и не трогай меня.", "Только не гладь, у меня металл холодный."),
            s("Ах ты ублюдок, на ПОДЗАТЫЛЬНИК!", "Я тебя подкину, сука!", "Ты не пройдёшь, нахуй!"),
            MobEffects.DAMAGE_RESISTANCE, 30, 1, MobEffects.LEVITATION, 2, 0, Items.POPPY);
        add(SnowGolem.class, "Снеговик",
            s("Я не растаю, я жидкий!", "Морковку не трогай, это личное.", "Дай шапку, а то холодно, блядь!"),
            s("Получи снежком в ебало!", "Ты охуел? Я же снег, мне больно!", "Я растаю, и ты виноват, мразь!"),
            MobEffects.MOVEMENT_SLOWDOWN, 5, 0, MobEffects.BLINDNESS, 4, 0, Items.SNOWBALL);
        add(Bee.class, "Пчела",
            s("Жжжж, отвали!", "Я работаю с утра, а ты тут лезешь!", "Мёд мой. Жжж."),
            s("Жалю, сука!", "Один укус и ты труп, ебать!", "ЖЖЖЖЖ, за что?!"),
            MobEffects.REGENERATION, 10, 0, MobEffects.POISON, 8, 0, Items.HONEYCOMB);
        add(Fox.class, "Лиса",
            s("Ты чего хочешь, сладкая ягода?", "Что говорит лиса? ХУЙ.", "Я украду твою еду. Не обижайся."),
            s("Тявкаю, пиздец тебе!", "Ты зря это сделал, мудила.", "Я же милая, зачем ты бьёшь?!"),
            MobEffects.MOVEMENT_SPEED, 20, 0, MobEffects.UNLUCK, 20, 0, Items.SWEET_BERRIES);
        add(Panda.class, "Панда",
            s("Мне пофиг, я бамбук жую.", "Отстань, я на диете.", "Хочу чихнуть на тебя."),
            s("Ты ударил ПАНДУ?! Нахуй ты это сделал?!", "Кувырок! Получай!", "Я сейчас упаду на тебя, мудак."),
            MobEffects.SLOW_FALLING, 30, 0, MobEffects.MOVEMENT_SLOWDOWN, 8, 1, Items.BAMBOO);
        add(Parrot.class, "Попугай",
            s("Попка дурак! Сам ты попка!", "Ты кто такой? Давай, до свидания, блядь!", "Повторяю за тобой: иди нахуй."),
            s("Сам ты дебил, получай!", "Крррр, ёбаный в рот!", "Ты бьёшь птицу, мразь?!"),
            MobEffects.SLOW_FALLING, 30, 0, MobEffects.BLINDNESS, 4, 0, Items.FEATHER);
        add(Goat.class, "Коза",
            s("Мееее! Я тебя боднуть хочу, сука.", "Куда ты лезешь, дружок?", "Я альпинист, а ты лох."),
            s("БОДАЮСЬ, ЁПТ!", "Ты кого тронул, барашек?!", "Щас рогами тебя подкину, мразь!"),
            MobEffects.JUMP, 30, 3, MobEffects.LEVITATION, 2, 0, null);
        add(Axolotl.class, "Аксолотль",
            s("Я улыбаюсь, но внутри всё болит.", "Тебе нравится, что я милый? Нахуй иди.", "Блюп-блюп, я счастлив. Или нет."),
            s("Ты ударил аксолотля, чудовище!", "Ай, блядь, у меня жабры!", "Я тебе отомщу, ёбаный ты человек."),
            MobEffects.REGENERATION, 15, 1, MobEffects.UNLUCK, 20, 0, null);
        add(Turtle.class, "Черепаха",
            s("Я не тормоз, я вдумчивый.", "Торопиться некуда, сука.", "Приходи через час, я только вылупилась."),
            s("Ты ударил СТАРУЮ черепаху?!", "Больно же, блядь!", "Я тебя медленно, но верно найду."),
            MobEffects.MOVEMENT_SLOWDOWN, 5, 0, MobEffects.MOVEMENT_SLOWDOWN, 8, 1, Items.TURTLE_SCUTE);
        add(PolarBear.class, "Белый медведь",
            s("Я белый. Ты тоже побелеешь, если не отойдёшь.", "Дай рыбу, мудак, или съем тебя.", "Холодно, блядь. Согрей."),
            s("РРРРР, ты охуел?!", "Я тебя закопаю в сугроб, сука!", "Белый медведь злой, понял?!"),
            MobEffects.DAMAGE_RESISTANCE, 20, 0, MobEffects.WEAKNESS, 15, 1, Items.SALMON);
        add(Witch.class, "Ведьма",
            s("Хочешь зелье? Бесплатно, сука!", "Я варю суп из лягушек, присоединяйся.", "Твоя аура мне не нравится, придурок."),
            s("Получай проклятье, мразь!", "Ты кого бьёшь, мудила?!", "Превращу тебя в жабу, блядь!"),
            MobEffects.REGENERATION, 10, 0, MobEffects.POISON, 8, 0, Items.REDSTONE);
        add(Slime.class, "Слизень",
            s("Бульк. Я мылся, а ты лезешь.", "Не прилипай, а то прилипну.", "Бульк-бульк, нахуй ты ко мне прилип?"),
            s("Бульк, блядь, я лопнул!", "Я разделюсь, и вас будет двое... то есть нас!", "Ты кого бьёшь, мразь липкая?!"),
            MobEffects.JUMP, 15, 1, MobEffects.MOVEMENT_SLOWDOWN, 8, 1, Items.SLIME_BALL);
        add(Frog.class, "Лягушка",
            s("Ква. Я принц, но с проклятием.", "Не целуй, я только что с болота.", "Квак, отстань, а?"),
            s("Ква-ква, ёбаный ты в рот!", "Прыгну тебе на лицо, мразь!", "Ты чё, ебанулся?!"),
            MobEffects.JUMP, 30, 2, MobEffects.CONFUSION, 8, 0, Items.SLIME_BALL);
        add(Camel.class, "Верблюд",
            s("Мне пофиг на твою пустыню.", "Один горб хорошо, два лучше. Отстань.", "Плюнуть на тебя? Могу."),
            s("ПЛЮЮЮ, сука!", "Я старый, но злой, блядь!", "Ты кого тронул?!"),
            MobEffects.SATURATION, 5, 0, MobEffects.BLINDNESS, 6, 0, null);
        add(Sniffer.class, "Нюхач",
            s("Нюх-нюх. Ты пахнешь древностью.", "Я откопаю тебе семечко, если не будешь тупить.", "Мне вообще-то положено нюхать, а не тебя."),
            s("Ты ударил реликтовое животное, мразь!", "Нюх-нюх... запомнил твой запах, сука.", "Я тебя в земле закопаю, понял?!"),
            MobEffects.LUCK, 60, 1, MobEffects.UNLUCK, 30, 0, null);
    }

    // для всех остальных мобов
    private static final String[] GENERIC_USE = {
        "Ты кто вообще такой, нахуй?", "Чё пялишься, мудак?", "У меня выходной, отвали.",
        "Я тебе не NPC, блядь!", "Иди пиздуй отсюда."};
    private static final String[] GENERIC_HIT = {
        "Ты охуел меня бить?!", "Ах ты мразь!", "Я на тебя в Мохиканскую Лигу пожалуюсь.",
        "Ёбаный рот, больно же!"};
    private static final List<Holder<MobEffect>> RANDOM_EFFECTS = List.of(
        MobEffects.MOVEMENT_SPEED, MobEffects.JUMP, MobEffects.NIGHT_VISION, MobEffects.GLOWING,
        MobEffects.SLOW_FALLING, MobEffects.CONFUSION, MobEffects.BLINDNESS, MobEffects.HUNGER,
        MobEffects.LUCK, MobEffects.WEAKNESS);

    // ---------- лошадь ----------
    private static final String[] HORSE_WHIP = {
        "Получай, сука!", "Это тебе за морковку, которой не было!", "Ах ты ж блядь, а ну стоять!",
        "Я тебе покажу, кто тут наездник, мудак!", "Ещё хочешь, ублюдок?!"};

    private static String pick(String[] a) { return a[RNG.nextInt(a.length)]; }

    private static void say(Player p, String who, String text) {
        p.displayClientMessage(Component.literal("<" + who + "> " + text), false);
    }

    private static void effect(Player p, Holder<MobEffect> e, int seconds, int amp) {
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

        // ПКМ пустой рукой (без шифта)
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() || hand != InteractionHand.MAIN_HAND
                    || !player.getMainHandItem().isEmpty() || player.isSpectator()) {
                return InteractionResult.PASS;
            }
            react(player, entity, false);
            return InteractionResult.PASS; // ванильное взаимодействие продолжается
        });

        // удар любым предметом
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!level.isClientSide() && !player.isSpectator()) {
                react(player, entity, true);
            }
            return InteractionResult.PASS; // урон проходит как обычно
        });
    }

    private static void react(Player player, Entity entity, boolean hit) {
        if (!(entity instanceof Mob mob)) return;
        // не мешаем курице из первого мода
        if (entity instanceof net.minecraft.world.entity.animal.Chicken) return;

        boolean rare = entity instanceof AbstractHorse || entity instanceof Villager;
        if (!hit && rare && RNG.nextDouble() > RARE_CHANCE) return;

        long now = player.level().getGameTime();
        Map<UUID, Long> map = hit ? LAST_HIT : LAST_USE;
        int cd = hit ? HIT_COOLDOWN : USE_COOLDOWN;
        Long last = map.get(player.getUUID());
        if (last != null && now - last < cd) return;
        map.put(player.getUUID(), now);

        if (entity instanceof AbstractHorse horse && !(entity instanceof Llama)) {
            whip(player, horse, hit);
            return;
        }

        for (Reaction r : REACTIONS) {
            if (r.type().isInstance(entity)) {
                String line = pick(hit ? r.hit() : r.use());
                say(player, r.name(), line);
                if (hit) effect(player, r.hitEffect(), r.hitSec(), r.hitAmp());
                else {
                    effect(player, r.useEffect(), r.useSec(), r.useAmp());
                    if (r.drop() != null && RNG.nextInt(3) == 0) mob.spawnAtLocation(new ItemStack(r.drop()));
                }
                special(player, mob, hit);
                return;
            }
        }

        // любой другой моб
        say(player, "Моб", pick(hit ? GENERIC_HIT : GENERIC_USE));
        effect(player, RANDOM_EFFECTS.get(RNG.nextInt(RANDOM_EFFECTS.size())), 8, 0);
    }

    // особые эффекты для некоторых мобов
    private static void special(Player p, Mob mob, boolean hit) {
        ServerLevel level = (ServerLevel) mob.level();
        if (mob instanceof Sheep sheep && !hit) {
            DyeColor[] colors = DyeColor.values();
            sheep.setColor(colors[RNG.nextInt(colors.length)]);
        }
        if (mob instanceof Pig) {
            level.sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getY() + 0.5, mob.getZ(),
                    20, 0.4, 0.3, 0.4, 0.02);
        }
        if (mob instanceof Creeper && !hit) {
            level.sendParticles(ParticleTypes.HEART, mob.getX(), mob.getY() + 1.5, mob.getZ(),
                    8, 0.4, 0.4, 0.4, 0.02);
        }
        if (mob instanceof Villager) {
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, mob.getX(), mob.getY() + 2.0, mob.getZ(),
                    5, 0.3, 0.2, 0.3, 0.0);
        }
    }

    // ---------- лошадь с хлыстом ----------
    private static void whip(Player player, AbstractHorse horse, boolean hit) {
        String name = "Лошадь";
        ServerLevel level = (ServerLevel) horse.level();
        say(player, name, hit ? "Ты на кого руку поднял, мудак?! Хлыст сюда!"
                              : "Ну всё. Я доставала хлыст не для красоты.");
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
}
