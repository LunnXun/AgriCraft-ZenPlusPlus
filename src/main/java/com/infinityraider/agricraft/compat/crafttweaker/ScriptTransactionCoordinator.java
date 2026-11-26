package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import crafttweaker.CraftTweakerAPI;
import crafttweaker.runtime.ScriptLoader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/** Coordinates atomic CraftTweaker loader commits for every AgriCraft domain. */
final class ScriptTransactionCoordinator {
    static final ScriptTransactionCoordinator GLOBAL = new ScriptTransactionCoordinator();

    private final Deque<Transaction> transactions = new ArrayDeque<>();
    private final List<Object> committed = new ArrayList<>();
    private boolean accepting = true;

    void begin(ScriptLoader loader, boolean syntax) {
        transactions.push(new Transaction(loader, syntax));
    }

    void error() {
        if (!transactions.isEmpty()) transactions.peek().errors = true;
    }

    void finish(ScriptLoader loader, boolean successful) {
        Transaction transaction = remove(loader);
        if (transaction != null && accepting && successful && !transaction.syntax && !transaction.errors) {
            committed.addAll(transaction.operations);
        } else if (transaction != null && !transaction.syntax && !transaction.operations.isEmpty()) {
            log("Discarded AgriCraft ZenScript operations from failed loader " + loader.getMainName());
        }
    }

    void abort(ScriptLoader loader) {
        remove(loader);
    }

    boolean submit(Object operation, String id) {
        if (!accepting) {
            log("Ignoring AgriCraft ZenScript definition after startup registration: " + id);
            return false;
        }
        if (transactions.isEmpty()) {
            log("Ignoring AgriCraft ZenScript definition outside a CraftTweaker loader: " + id);
            return false;
        }
        Transaction transaction = transactions.peek();
        if (transaction.syntax) return false;
        transaction.operations.add(operation);
        return true;
    }

    <T> List<T> take(Class<T> type) {
        List<T> result = new ArrayList<>();
        Iterator<Object> iterator = committed.iterator();
        while (iterator.hasNext()) {
            Object operation = iterator.next();
            if (type.isInstance(operation)) {
                result.add(type.cast(operation));
                iterator.remove();
            }
        }
        return result;
    }

    void close() {
        accepting = false;
        transactions.clear();
        committed.clear();
    }

    void resetForTests() {
        accepting = true;
        transactions.clear();
        committed.clear();
    }

    boolean isAccepting() {
        return accepting;
    }

    private Transaction remove(ScriptLoader loader) {
        for (Iterator<Transaction> iterator = transactions.iterator(); iterator.hasNext();) {
            Transaction transaction = iterator.next();
            if (transaction.loader == loader) {
                iterator.remove();
                return transaction;
            }
        }
        return null;
    }

    static void log(String message) {
        AgriCore.getLogger("agricraft-zenscript").warn(message);
        CraftTweakerAPI.logWarning("[AgriCraft] " + message);
    }

    private static final class Transaction {
        final ScriptLoader loader;
        final boolean syntax;
        final List<Object> operations = new ArrayList<>();
        boolean errors;

        Transaction(ScriptLoader loader, boolean syntax) {
            this.loader = loader;
            this.syntax = syntax;
        }
    }
}
