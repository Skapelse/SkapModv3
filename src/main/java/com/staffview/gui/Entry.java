package com.staffview.gui;

import com.staffview.Module;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * A module, or a settings group when {@code on} is null. {@code rows} is asked
 * every frame, so the list can change with the settings.
 */
record Entry(String id, String name, String description, Module.Category category,
		BooleanSupplier on, Runnable toggle, Supplier<List<Row>> rows) {
}
