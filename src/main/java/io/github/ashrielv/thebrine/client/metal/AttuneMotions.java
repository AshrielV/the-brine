package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.metal.Attune;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How each of them puts some of its power into a sign on the ground or on a wall. The Flicker and the blaze of a metal do the same, with as many rods as they have. */
final class AttuneMotions {
    private static final float ACT = Attune.ACT, END = Attune.END;
    /** The middle of its head, how wide its rods usually circle, and where the ground is, in pixels. */
    private final float head, wide, floor;
    private final int rods, hot;
    private final Moment now;
    private final float t;
    /** Whether the rods are where they are needed, how much of the time until it happens has passed, and the moment when it does. */
    private final float up, charge, hit;

    private AttuneMotions(Moment now, boolean flicker) {
        this.now = now;
        this.rods = now.pose.rods;
        this.hot = flicker ? 1 : -1;
        this.head = flicker ? 4 : 0;
        this.wide = flicker ? 6 : 8;
        this.floor = flicker ? 22 : 30;
        this.t = now.ticks;
        this.up = Ease.over(this.t, 0, 9) * (1 - Ease.smooth(this.t, ACT + 8, END));
        this.charge = Ease.part(this.t, 4, ACT) * (this.t < ACT ? 1 : 0);
        this.hit = Ease.hit(this.t, ACT, 10);
    }

    static void animate(Metal metal, Moment now, boolean flicker) {
        AttuneMotions motions = new AttuneMotions(now, flicker);
        switch (metal) {
            case LEAD -> motions.lead();
            case PLATINUM -> motions.platinum();
            case GOLD -> motions.gold();
            case IRON -> motions.iron();
            case DAWNSTONE -> motions.dawnstone();
            case SILVER -> motions.silver();
            case COPPER -> motions.copper();
            case TIN -> motions.tin();
            case ZINC -> motions.zinc();
            case ALUMINUM -> motions.aluminum();
            case ELECTRUM -> motions.electrum();
            case NICKEL -> motions.nickel();
            case BRONZE -> motions.bronze();
            case BRASS -> motions.brass();
            case CONSTANTAN -> motions.constantan();
            case INVAR -> motions.invar();
            case MITHRIL -> motions.mithril();
            case URANIUM -> motions.uranium();
        }
        now.blend = 6;
    }

    // What they have in common

    private Pose.Part part() {
        return new Pose(1, this.hot).rod(0);
    }

    private float around(int rod) {
        return rod * Mth.TWO_PI / this.rods;
    }

    /** A rod at this place, seen from the head, that points this way. */
    private Pose.Part ahead(float x, float y, float z, float wayX, float wayY, float wayZ) {
        Vector3f at = this.now.aimed(x, y, z), way = this.now.aimed(wayX, wayY, wayZ);
        return this.part().at(at.x, at.y + this.head, at.z).point(way.x, way.y, way.z);
    }

    private Pose.Part put(int rod, Pose.Part where, float share) {
        Pose.Part part = this.now.pose.rod(rod);
        // Rods that are not there do not come back for this.
        where.size *= part.size;
        return part.mix(where, share);
    }

    private void heat(int rod, float heat) {
        Pose.Part part = this.now.pose.rod(rod);
        part.heat = Math.max(part.heat, Mth.clamp(heat, 0, 1));
    }

    private void nod(float down, float roll) {
        this.now.pose.head().turn.mul(new Quaternionf().rotationXYZ(down, 0, roll));
    }

    private void back(float much) {
        Vector3f kick = this.now.aimed(0, 0, much);
        this.now.pose.head().move(kick.x, kick.y, kick.z);
    }

    /** From 1 in the moment of each beat to 0 right in between, with one every {@code every} ticks until it is done. */
    private float beat(float every) {
        if (this.t > ACT) return 1 - Ease.smooth(this.t, ACT, ACT + 6);
        float in = Mth.positiveModulo(this.t - ACT, every) / every;
        return Mth.abs(in * 2 - 1);
    }

    /** What is left of the last beat. */
    private float echo(float every) {
        if (this.t > ACT) return this.hit;
        return this.t < ACT - every * 2 ? 0 : Ease.hit(Mth.positiveModulo(this.t - ACT, every), 0, every * 0.7F);
    }

    // One by one

    /** Lifts all of its rods as if they weighed a ton, and drops them. */
    private void lead() {
        float drop = Ease.in(this.t, ACT - 6, ACT), lift = Ease.smooth(this.t, 0, ACT - 7);
        for (int i = 0; i < this.rods; i++) {
            float around = this.around(i) + 0.3F, far = this.wide * (0.95F + this.hit * 0.25F), y = Mth.lerp(drop, this.head - 9 * lift, this.floor - 4) - this.hit * 2.5F * (i % 3);
            this.put(i, this.part().at(Mth.cos(around) * far, y, Mth.sin(around) * far).lean(around, 0.12F + this.hit * 0.35F), this.up);
            this.heat(i, this.charge * 0.5F + this.hit);
        }
        this.now.pose.head().move(0, (drop * 5 - lift * 2.5F) * this.up, 0);
        this.now.shake(this.charge * this.charge * 0.3F + this.hit * 1.1F);
    }

    /** A burning glass that gets smaller and smaller. */
    private void platinum() {
        float focus = Ease.smooth(this.t, 5, ACT), far = Mth.lerp(focus, this.wide * 1.35F, 2.7F) + this.hit * 5;
        for (int i = 0; i < this.rods; i++) {
            float around = this.around(i) + this.now.age * 0.06F + focus * 3, x = Mth.cos(around), y = Mth.sin(around);
            this.put(i, this.ahead(x * (far + 3), y * (far + 3), -8 - focus * 4, x, y, -0.35F), this.up);
            this.heat(i, focus * (1 - Ease.smooth(this.t, ACT + 2, ACT + 9)));
        }
        this.back(this.hit * 3);
        this.now.pose.head().heat = focus * 0.6F * (1 - Ease.smooth(this.t, ACT, ACT + 8));
    }

    /** Bows, and the crown above its head opens. */
    private void gold() {
        float bow = Ease.smooth(this.t, 9, ACT) * (1 - Ease.smooth(this.t, ACT + 6, END));
        Quaternionf lean = new Quaternionf().rotationYXZ(this.now.headYaw, this.now.headPitch * 0.4F * bow + bow * 0.85F, 0);
        for (int i = 0; i < this.rods; i++) {
            float around = this.around(i) + this.now.age * 0.05F, far = this.wide * 0.85F + this.hit * 5 - this.charge;
            Pose.Part crown = this.part().at(Mth.cos(around) * far, -10 - (i & 1) * 2.5F, Mth.sin(around) * far).lean(around, 0.15F + this.hit * 0.9F);
            lean.transform(crown.at).add(0, this.head, 0);
            crown.turn.premul(lean);
            this.put(i, crown, this.up);
            this.heat(i, this.charge * 0.7F + this.hit);
        }
        this.nod(bow * 0.4F, 0);
        this.now.pose.head().move(0, bow * 2, 0);
    }

    /** Fills up like a bellows, and blows at it, first a little and then with all it has. */
    private void iron() {
        float puff = Ease.hit(this.t, 12, 8) * 0.7F + this.hit, full = Ease.smooth(this.t, 1, 11) - Ease.out(this.t, 12, 14) + Ease.smooth(this.t, 16, ACT - 1) - Ease.out(this.t, ACT, ACT + 3);
        for (int i = 0; i < this.rods; i++) {
            float around = this.around(i) + this.now.age * 0.05F, x = Mth.cos(around), y = Mth.sin(around), far = this.wide * (0.85F + full * 0.45F - puff * 0.2F);
            this.put(i, this.ahead(x * far, y * far, -5 + full * 2.5F - puff * 4, x * (0.2F + full * 0.6F), y * (0.2F + full * 0.6F), -1), this.up);
            this.heat(i, puff + full * 0.3F);
        }
        this.now.pose.head().size = 1 + full * 0.14F;
        this.back(full * 2 - puff * 2.5F);
        this.now.pose.head().heat = puff * 0.7F;
    }

    /** Takes aim with all barrels. The drum turns by one of them at a time. */
    private void dawnstone() {
        float step = Math.min(this.t, ACT) / 4, turn = ((int) step + Ease.smooth(step % 1 * 1.8F)) * Mth.TWO_PI / this.rods;
        for (int i = 0; i < this.rods; i++) {
            float around = this.around(i) + turn, x = Mth.cos(around), y = Mth.sin(around), far = this.wide * 0.8F + this.hit * 2.5F;
            this.put(i, this.ahead(x * far, y * far, -8 + this.hit * 6, x * this.hit * 0.6F, y * this.hit * 0.6F, -1), this.up);
            // The one at the top is next.
            this.heat(i, this.charge * (y < -0.8F ? 1 : 0.3F) + this.hit);
        }
        this.back(this.hit * 3.5F);
    }

    /** Spreads its rods like the tail of a peacock, and one of them goes down like a needle. */
    private void silver() {
        float draw = Ease.smooth(this.t, 6, ACT - 4), stab = Ease.in(this.t, ACT - 4, ACT) * (1 - Ease.smooth(this.t, ACT + 4, ACT + 12));
        for (int i = 1; i < this.rods; i++) {
            float side = (i - this.rods / 2F) / (this.rods - 1) * 2, spread = side * 1.55F, far = this.wide * 1.35F;
            this.put(i, this.ahead(Mth.sin(spread) * far, -Mth.cos(spread) * far, 5 + draw * 1.5F, Mth.sin(spread), -Mth.cos(spread), 0.25F), this.up);
            this.now.pose.rod(i).move(Mth.sin(this.now.age * 3 + i) * stab * 0.7F, 0, Mth.cos(this.now.age * 3.4F + i) * stab * 0.7F);
        }
        Pose.Part needle = this.put(0, this.ahead(0, Mth.lerp(stab, -9 - draw * 2, 1), Mth.lerp(stab, 1 + draw * 4, -17), 0, Mth.lerp(stab, 0.5F, 0), -1), this.up);
        needle.stretch = 1 + stab * 0.7F;
        this.heat(0, Math.max(draw * 0.8F * (1 - stab), stab));
        this.back(draw * 1.5F - stab * 3);
    }

    /** Leans back, further and further, and kicks the sign with two of its rods. */
    private void copper() {
        float lean = Ease.smooth(this.t, 3, ACT - 4) * (1 - Ease.in(this.t, ACT - 3, ACT)), kick = Ease.in(this.t, ACT - 3, ACT) * (1 - Ease.smooth(this.t, ACT + 3, ACT + 12));
        for (int leg = 0; leg < 2; leg++) {
            Pose.Part rod = this.put(leg, this.ahead((leg * 2 - 1) * 2.6F, 7 - kick * 5, 1 + lean * 3 - kick * 17, 0, 0.3F * (1 - kick), -1), this.up);
            rod.stretch = 1 + kick * 0.6F;
            this.heat(leg, lean * 0.4F + kick);
        }
        for (int i = 2; i < this.rods; i++) {
            float around = this.around(i);
            this.now.pose.rod(i).move(0, lean * -1.5F, 0).lean(around, lean * 0.35F + this.hit * 0.6F);
        }
        // All of it turns around a point a little below its head.
        Quaternionf tip = new Quaternionf().rotationAxis(-lean * 0.6F + kick * 0.35F, new Quaternionf().rotationY(this.now.headYaw).transform(new Vector3f(1, 0, 0)));
        Vector3f middle = new Vector3f(0, this.head + 6, 0);
        for (Pose.Part part : this.now.pose.parts) {
            tip.transform(part.at.sub(middle)).add(middle);
            part.turn.premul(tip);
        }
    }

    /** Loses one rod after the other, which was not the plan, and gets them all back. */
    private void tin() {
        float all = 0;
        for (int i = 0; i < this.rods; i++) {
            float late = i * 9F / this.rods, fall = Ease.in(this.t, 1 + late, 7 + late), rise = Ease.over(this.t, ACT - 2 + late, ACT + 6 + late), around = this.around(i) + i * i * 0.4F;
            float far = this.wide * (1.1F + i % 3 * 0.2F), bounce = Math.abs(Mth.sin(Math.max(0, this.t - 7 - late) * 0.9F)) * Ease.hit(this.t, 7 + late, 8) * 5, down = fall * (1 - rise);
            this.put(i, this.part().at(Mth.cos(around) * far, this.floor - bounce, Mth.sin(around) * far).point(Mth.cos(around + 1.2F), 0.08F, Mth.sin(around + 1.2F)), Math.max(0, down));
            this.heat(i, Ease.hit(this.t, ACT + late, 9));
            all += Math.max(0, down) / this.rods;
        }
        // It looks after them, this way and that.
        this.now.pose.head().move(0, all * 4, 0);
        this.nod(all * 0.15F, Mth.sin(this.t * 0.42F) * 0.2F * all);
    }

    /** Paws at the ground like a horse, with its other rods for a mane. */
    private void zinc() {
        float on = this.up * Ease.smooth(this.t, 0, 7);
        for (int leg = 0; leg < 2; leg++) {
            float beat = this.beat(6), swing = leg == 0 ? beat : 0.35F, lift = leg == 0 ? (1 - beat) * 4.5F : 0;
            this.put(leg, this.ahead((leg * 2 - 1) * 3.2F, 10 - lift, -4 - swing * 7, 0, 1, 0.9F - swing * 1.6F), on);
            this.heat(leg, leg == 0 ? this.echo(6) : 0);
        }
        for (int i = 2; i < this.rods; i++) {
            int row = (i - 2) / 2, side = (i & 1) * 2 - 1;
            float wave = Mth.sin(this.t * 0.5F - row * 0.9F) * 0.25F;
            this.put(i, this.ahead(side * 2.4F, -7 + row * 4, 4 + row * 1.6F, side * 0.25F, -0.55F + wave, 1), on);
        }
        this.nod(0.22F * on + this.echo(6) * 0.25F, 0);
    }

    /** Two turns on the spot with its rods flying out, and at the end one of them points at the sign. */
    private void aluminum() {
        float turn = Ease.smooth(this.t, 2, ACT) * Mth.TWO_PI * 2, flare = Mth.sin(Ease.part(this.t, 2, ACT) * Mth.PI), point = Ease.out(this.t, ACT - 3, ACT + 1) * (1 - Ease.smooth(this.t, ACT + 7, END));
        for (int i = 0; i < this.rods; i++) {
            float around = this.around(i) + turn, far = this.wide * (0.75F + flare * 0.7F);
            this.put(i, this.part().at(Mth.cos(around) * far, this.head + 8 - flare * 5, Mth.sin(around) * far).lean(around, -flare * 1.25F), this.up);
        }
        Pose.Part rapier = this.put(0, this.ahead(0, 1, -15, 0, 0, -1), point);
        rapier.stretch = 1 + this.hit * 0.4F;
        this.heat(0, point * (0.4F + this.hit));
        for (Pose.Part part : this.now.pose.parts) part.move(0, -flare * 4, 0);
        this.now.pose.head().turn.premul(new Quaternionf().rotationY(-turn));
    }

    /** Holds two rods close to each other until it crackles in between. */
    private void electrum() {
        for (int side = 0; side < 2; side++) {
            int way = side * 2 - 1;
            this.put(side, this.ahead(way * (9.5F - this.charge * 3.5F + this.hit * 4), 0, -9, -way, 0, -0.35F), this.up);
            this.heat(side, this.charge + this.hit);
        }
        for (int i = 2; i < this.rods; i++) {
            float around = this.around(i) + this.now.age * 0.09F, far = this.wide * 1.1F + this.hit * 5;
            this.put(i, this.part().at(Mth.cos(around) * far, this.head + 6, Mth.sin(around) * far).lean(around, this.charge * 0.5F), this.up);
            // It jumps from one to the next.
            this.heat(i, (int) (this.now.age * 0.7F) % (this.rods - 2) == i - 2 ? this.charge : this.hit * 0.6F);
        }
        this.now.shake(this.charge * this.charge * 0.45F);
        this.back(this.hit * 2.5F);
    }

    /** Its rods make a horseshoe magnet, which pulls at the sign until it comes loose with a jerk. */
    private void nickel() {
        float pull = Ease.smooth(this.t, 6, ACT) * (this.t < ACT ? 1 : 0), jerk = this.hit;
        for (int i = 0; i < this.rods; i++) {
            float share = (i / (this.rods - 1F)) * 2 - 1, turn = share * 1.9F, far = this.wide * 0.95F;
            // The two ends point ahead.
            float end = Ease.smooth(Math.abs(share), 0.55F, 1);
            this.put(i, this.ahead(Mth.sin(turn) * far, -Mth.cos(turn) * far, -5 - end * 5 - pull * 3 + jerk * 7, Mth.cos(turn) * (1 - end), Mth.sin(turn) * (1 - end), -end - 0.01F), this.up);
            this.heat(i, end * (pull + jerk));
        }
        this.back(-pull * 3 + jerk * 5);
        this.now.shake(pull * pull * 0.6F);
    }

    /** Beats two rods together, three times, and the others ring along. */
    private void bronze() {
        float open = 1 - this.beat(8), ring = this.echo(8);
        for (int side = 0; side < 2; side++) {
            int way = side * 2 - 1;
            this.put(side, this.ahead(way * (1.1F + open * 8), 3 - open * 2, -9, way * open * 0.5F, -1, 0), this.up);
            this.heat(side, ring);
        }
        for (int i = 2; i < this.rods; i++) {
            float around = this.around(i);
            this.now.pose.rod(i).move(Mth.cos(around) * ring * 2.2F, Mth.sin(this.now.age * 3 + i) * ring, Mth.sin(around) * ring * 2.2F).lean(around, ring * 0.25F);
        }
        this.nod(ring * 0.22F, 0);
    }

    /** The pipes of an organ, one after the other, and a chord at the end. */
    private void brass() {
        for (int i = 0; i < this.rods; i++) {
            float side = i - (this.rods - 1) / 2F, pop = Math.max(Ease.hit(this.t, 4 + i * 17F / this.rods, 8), this.hit), tall = 0.75F + i * 0.6F / this.rods;
            Pose.Part pipe = this.ahead(side * 17F / this.rods, -9 - tall * 3 - pop * 4 + Math.abs(side) * 0.4F, -5 + Math.abs(side) * 0.7F, side * 0.03F, -1, 0.1F);
            pipe.stretch = tall;
            this.put(i, pipe, this.up);
            this.heat(i, pop);
        }
        this.nod(-0.08F * this.up, Mth.sin(this.t * 0.36F) * 0.14F * this.up);
        this.now.pose.head().move(0, -this.hit * 2, 0);
    }

    /** Folds its rods into a cube, squeezes that, and lets go. */
    private void constantan() {
        float squeeze = Ease.smooth(this.t, 8, ACT) * (this.t < ACT ? 1 : 0), half = this.wide * (1.2F - squeeze * 0.5F + this.hit * 0.7F), middle = this.head + 1;
        for (int i = 0; i < this.rods; i++) {
            // Those that stand up, the lid, and the ground if there are enough of them.
            int corner = i % 4, x = corner == 0 || corner == 3 ? 1 : -1, z = corner < 2 ? 1 : -1;
            Pose.Part edge = this.part();
            if (i < 4) edge.at(x * half, middle, z * half).point(0, 1, 0);
            else {
                float y = middle + (i < 8 ? -half : half);
                if (corner % 2 == 0) edge.at(x * half, y, 0).point(0, 0, 1);
                else edge.at(0, y, z * half).point(1, 0, 0);
            }
            edge.stretch = half / 4.2F;
            this.put(i, edge, this.up);
            this.heat(i, squeeze * 0.6F + this.hit);
        }
        this.now.pose.head().size = 1 - squeeze * 0.12F * this.up;
        this.now.shake(squeeze * squeeze * 0.5F);
    }

    /** Strikes two rods together like flint and steel, above a bowl of all the others. */
    private void invar() {
        float open = 1 - this.beat(12), ring = this.echo(12);
        this.put(0, this.ahead(-2.5F, 1, -9, 1, -0.35F, -0.3F), this.up);
        this.put(1, this.ahead(1.5F + open * 6, -1.5F - open * 6 + ring * 3, -8.5F, -0.8F, 0.75F - open * 0.6F, -0.3F), this.up);
        this.heat(0, ring);
        this.heat(1, ring);
        for (int i = 2; i < this.rods; i++) {
            float around = this.around(i) + this.now.age * 0.02F, far = this.wide * 0.8F;
            this.put(i, this.part().at(Mth.cos(around) * far, this.head + 11, Mth.sin(around) * far).lean(around, 0.7F), this.up);
            this.heat(i, this.hit * 0.6F);
        }
        this.nod(ring * 0.15F, 0);
    }

    /** The salute of a fencer: blade up in front of the face, down to the side, and then straight at the sign. */
    private void mithril() {
        float raise = Ease.smooth(this.t, 0, 7), aside = Ease.smooth(this.t, 11, 17), thrust = Ease.in(this.t, ACT - 4, ACT) * (1 - Ease.smooth(this.t, ACT + 8, END));
        Pose.Part blade = this.ahead(0, -6, -7, 0, -1, 0).mix(this.ahead(9, 5, -6, 0.55F, 0.75F, -0.4F), aside).mix(this.ahead(0, 1, -16, 0, 0, -1), thrust);
        blade.stretch = 1.35F;
        this.put(0, blade, raise * (1 - Ease.smooth(this.t, ACT + 8, END)));
        this.heat(0, raise * 0.3F + this.hit);
        for (int i = 1; i < this.rods; i++) {
            // The others hang behind it like a cape.
            float side = i - this.rods / 2F, sway = Mth.sin(this.t * 0.25F + side * 0.5F) * 0.12F;
            this.put(i, this.ahead(side * 2.1F, 5 + Math.abs(side) * 0.5F, 7 - Math.abs(side) * 0.6F + thrust * 3, side * 0.06F, 1, 0.3F + sway + thrust * 0.6F), this.up);
        }
        this.nod(0.3F * raise * (1 - aside), 0);
        this.back(aside * 1.5F * (1 - thrust) - thrust * 3);
    }

    /** Taps two rods together, tip to tip, and with every tap all of it gets brighter. */
    private void uranium() {
        float open = 1 - this.beat(8), ring = this.echo(8), hot = Ease.part(this.t, 6, ACT) * (1 - Ease.smooth(this.t, ACT + 4, END));
        for (int side = 0; side < 2; side++) {
            int way = side * 2 - 1;
            this.put(side, this.ahead(way * (4.4F + open * 4), -1, -8, -way, open * 0.35F, 0), this.up);
            this.heat(side, Math.max(ring, hot));
        }
        for (int i = 2; i < this.rods; i++) {
            float around = this.around(i) + this.now.age * 0.04F, far = this.wide * 1.05F + ring * 3.5F;
            this.put(i, this.part().at(Mth.cos(around) * far, this.head + 5, Mth.sin(around) * far).lean(around, ring * 0.4F), this.up);
            this.heat(i, hot * 0.6F);
        }
        this.now.pose.head().heat = hot * 0.55F;
        this.now.shake(hot * 0.25F);
    }
}
