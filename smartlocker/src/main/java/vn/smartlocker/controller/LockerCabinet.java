package vn.smartlocker.controller;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import vn.smartlocker.model.Models.Area;
import vn.smartlocker.model.Models.Cabinet;
import vn.smartlocker.model.Models.CabinetLayout;
import vn.smartlocker.model.Models.MapLocker;

public record LockerCabinet(String name, String address, CabinetLayout layout, List<List<Door>> rows) {
    static List<LockerCabinet> from(Area area, List<Cabinet> cabinets, List<MapLocker> lockers) {
        Map<Integer, Map<Integer, MapLocker>> byCabinet = new HashMap<>();
        Map<String, Deque<MapLocker>> unassigned = new HashMap<>();
        for (MapLocker item : lockers) {
            var locker = item.locker();
            if (locker.cabinetId() == null) {
                String size = locker.size().strip().toUpperCase(Locale.ROOT);
                unassigned.computeIfAbsent(size, key -> new ArrayDeque<>()).addLast(item);
            } else {
                byCabinet.computeIfAbsent(locker.cabinetId(), key -> new HashMap<>()).put(locker.cabinetPosition(), item);
            }
        }
        List<LockerCabinet> result = new ArrayList<>();
        for (Cabinet cabinet : cabinets) {
            Map<Integer, MapLocker> positions = byCabinet.getOrDefault(cabinet.id(), Map.of());
            result.add(new LockerCabinet(cabinet.name(), cabinet.address(), cabinet.layout(),
                    rows(cabinet.layout(), (position, size) -> positions.get(position))));
        }
        // Older areas and newly added lockers can still be browsed before they are assigned to a cabinet.
        int next = 1;
        while (CabinetLayout.UNIFORM.positions().stream().anyMatch(unassigned::containsKey)) {
            var layout = CabinetLayout.UNIFORM;
            result.add(new LockerCabinet("Cụm bổ sung " + next++, area.address(), layout,
                    rows(layout, (position, size) -> unassigned.containsKey(size) ? unassigned.get(size).pollFirst() : null)));
            unassigned.values().removeIf(Deque::isEmpty);
        }
        return result;
    }

    Stream<MapLocker> lockers() {
        return rows.stream().flatMap(List::stream).map(Door::item).filter(Objects::nonNull);
    }

    private static List<List<Door>> rows(CabinetLayout layout, BiFunction<Integer, String, MapLocker> itemAt) {
        int position = 0;
        List<List<Door>> result = new ArrayList<>();
        for (List<String> row : layout.rows()) {
            List<Door> doors = new ArrayList<>();
            for (String size : row) {
                doors.add(new Door(size, itemAt.apply(++position, size)));
            }
            result.add(doors);
        }
        return result;
    }

    public record Door(String size, MapLocker item) {
        public String getSize() {
            return size;
        }
    }
}
