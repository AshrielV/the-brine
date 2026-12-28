package io.github.ashrielv.thebrine.client.metal;

import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where all the parts of a Flicker or blaze are, in pixels of the model, where y points down, minus z is ahead and minus x is its right.
 * The head comes after the rods. Each part turns around its middle.
 */
final class Pose {
    static final class Part {
        final Vector3f at = new Vector3f();
        final Quaternionf turn = new Quaternionf();
        float size = 1;
        /** How much longer than usual it is. */
        float stretch = 1;
        /** How red-hot and how cold it is, on top of its usual look. */
        float heat, dull;
        /** Which end is the hot one: 1 for the lower, -1 for the upper. */
        private final float hot;

        private Part(float hot) {
            this.hot = hot;
        }

        void set(Part other) {
            this.at.set(other.at);
            this.turn.set(other.turn);
            this.size = other.size;
            this.stretch = other.stretch;
            this.heat = other.heat;
            this.dull = other.dull;
        }

        Part at(float x, float y, float z) {
            this.at.set(x, y, z);
            return this;
        }

        Part move(float x, float y, float z) {
            this.at.add(x, y, z);
            return this;
        }

        /** Points the hot end in this direction. */
        Part point(float x, float y, float z) {
            this.turn.rotationTo(new Vector3f(0, this.hot, 0), new Vector3f(x, y, z).normalize());
            return this;
        }

        /** Leans the upper end away from the middle by this angle, for a rod at that angle around it. */
        Part lean(float around, float angle) {
            this.turn.rotationAxis(angle, -Mth.sin(around), 0, Mth.cos(around));
            return this;
        }

        /** Goes part of the way to somewhere else. */
        Part mix(Part other, float share) {
            this.at.lerp(other.at, share);
            this.turn.slerp(other.turn, share);
            this.size = Mth.lerp(share, this.size, other.size);
            this.stretch = Mth.lerp(share, this.stretch, other.stretch);
            return this;
        }
    }

    final int rods;
    final Part[] parts;

    /** @param hot which end of the rods is the hot one: 1 for the lower one, like those of a Flicker, or -1 for the upper one, like those of a blaze */
    Pose(int rods, int hot) {
        this.rods = rods;
        this.parts = new Part[rods + 1];
        for (int i = 0; i <= rods; i++) this.parts[i] = new Part(hot);
    }

    Part rod(int rod) {
        return this.parts[rod];
    }

    Part head() {
        return this.parts[this.rods];
    }

    void reset() {
        for (Part part : this.parts) {
            part.at.zero();
            part.turn.identity();
            part.size = part.stretch = 1;
            part.heat = part.dull = 0;
        }
    }

    Pose copy() {
        Pose copy = new Pose(this.rods, 1);
        copy.set(this);
        return copy;
    }

    void set(Pose other) {
        for (int i = 0; i < this.parts.length; i++) this.parts[i].set(other.parts[i]);
    }

    /** Goes part of the way to another one, also with how hot everything is. */
    void mix(Pose other, float share) {
        for (int i = 0; i < this.parts.length; i++) {
            Part part = this.parts[i].mix(other.parts[i], share);
            part.heat = Mth.lerp(share, part.heat, other.parts[i].heat);
            part.dull = Mth.lerp(share, part.dull, other.parts[i].dull);
        }
    }

    void heat(float heat) {
        for (Part part : this.parts) part.heat = Math.max(part.heat, heat);
    }
}
