package dev.bastion.gametest;

import net.minecraft.gametest.framework.GameTestHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Steps of a test that are only known once an earlier one has run. GameTestHelper.runAtTickTime puts them in the very map it is
 * going through, which now and then breaks it and takes the server down; these wait in a list of their own.
 */
final class Later {
    private record Step(long tick, Runnable run) {
    }

    private final GameTestHelper helper;
    private final List<Step> steps = new ArrayList<>();
    private final List<Runnable> always = new ArrayList<>();

    Later(GameTestHelper helper) {
        this.helper = helper;
        helper.onEachTick(this::tick);
    }

    void at(long tick, Runnable run) {
        steps.add(new Step(tick, run));
    }

    /** Every tick from now on. */
    void each(Runnable run) {
        always.add(run);
    }

    private void tick() {
        for (int i = 0; i < always.size(); i++) always.get(i).run();
        for (int i = 0; i < steps.size(); i++) {
            Step step = steps.get(i);
            if (step.tick > helper.getTick()) continue;
            steps.remove(i--);
            step.run.run();
        }
    }
}
