import java.io.*;
import java.util.*;

public class Main {

    static final class Order {
        final int id;
        final long price;
        long qty;
        final boolean isBuy;
        boolean active = true;   // false: полностью исполнена или отменена

        Order(int id, long price, long qty, boolean isBuy) {
            this.id = id;
            this.price = price;
            this.qty = qty;
            this.isBuy = isBuy;
        }
    }

    // Уровни цен: sells по возрастанию, buys по убыванию. Внутри уровня FIFO.
    private final TreeMap<Long, ArrayDeque<Order>> sells = new TreeMap<>();
    private final TreeMap<Long, ArrayDeque<Order>> buys = new TreeMap<>(Comparator.reverseOrder());
    // Поиск заявки по id для CANCEL за O(1)
    private final HashMap<Integer, Order> byId = new HashMap<>();
    private final StringBuilder out = new StringBuilder();

    private void submit(int id, long price, long qty, boolean isBuy) {
        TreeMap<Long, ArrayDeque<Order>> opp = isBuy ? sells : buys;
        long rem = qty;

        while (rem > 0) {
            Map.Entry<Long, ArrayDeque<Order>> e = opp.firstEntry();
            if (e == null) break;
            long levelPrice = e.getKey();
            if (isBuy ? levelPrice > price : levelPrice < price) break;

            ArrayDeque<Order> q = e.getValue();
            Order r = liveHead(q);
            if (r == null) {            // на уровне остались только отменённые заявки
                opp.remove(levelPrice);
                continue;
            }

            long t = Math.min(rem, r.qty);
            if (isBuy) {
                out.append("TRADE ").append(id).append(' ').append(r.id);
            } else {
                out.append("TRADE ").append(r.id).append(' ').append(id);
            }
            out.append(' ').append(r.price).append(' ').append(t).append('\n');

            rem -= t;
            r.qty -= t;
            if (r.qty == 0) {
                r.active = false;
                byId.remove(r.id);
                q.pollFirst();
                if (q.isEmpty()) opp.remove(levelPrice);
            }
        }

        if (rem > 0) {
            Order o = new Order(id, price, rem, isBuy);
            byId.put(id, o);
            (isBuy ? buys : sells)
                    .computeIfAbsent(price, k -> new ArrayDeque<>())
                    .addLast(o);
        }
    }

    // Убирает отменённые заявки из начала очереди и возвращает первую живую (или null)
    private static Order liveHead(ArrayDeque<Order> q) {
        while (!q.isEmpty() && !q.peekFirst().active) q.pollFirst();
        return q.peekFirst();
    }

    private void cancel(int id) {
        Order o = byId.remove(id);
        if (o != null) o.active = false;   // физически удалится лениво при сопоставлении
    }

    private void printBook() {
        out.append("BOOK\n");
        for (ArrayDeque<Order> q : sells.values()) {
            for (Order o : q) {
                if (o.active) {
                    out.append("SELL ").append(o.id).append(' ')
                       .append(o.price).append(' ').append(o.qty).append('\n');
                }
            }
        }
        for (ArrayDeque<Order> q : buys.values()) {
            for (Order o : q) {
                if (o.active) {
                    out.append("BUY ").append(o.id).append(' ')
                       .append(o.price).append(' ').append(o.qty).append('\n');
                }
            }
        }
    }

    public static void main(String[] args) throws IOException {
        Main exchange = new Main();
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));

        String line;
        while ((line = in.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) continue;
            String[] p = line.split("\\s+");
            String cmd = p[0];

            if (cmd.equals("END")) break;
            if (cmd.equals("BUY")) {
                exchange.submit(Integer.parseInt(p[1]), Long.parseLong(p[2]), Long.parseLong(p[3]), true);
            } else if (cmd.equals("SELL")) {
                exchange.submit(Integer.parseInt(p[1]), Long.parseLong(p[2]), Long.parseLong(p[3]), false);
            } else if (cmd.equals("CANCEL")) {
                exchange.cancel(Integer.parseInt(p[1]));
            }
        }

        exchange.printBook();
        System.out.print(exchange.out);
        System.out.flush();
    }
}