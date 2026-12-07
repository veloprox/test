package dev.pfotenhain.ort;

import java.time.DayOfWeek;

/**
 * Ein Bereich mit eigener Musik/Ambiente (Laden, Museum, Rathaus, Lagerfeuer …).
 * Optional nur an einem Wochentag in einem Stundenfenster aktiv (z. B. Rowans Samstagskonzert).
 */
public record Place(String id, String world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                    String music, String ambience, DayOfWeek day, int fromHour, int toHour) {

    public boolean contains(String world, double x, double y, double z) {
        return this.world.equals(world)
                && x >= minX && x < maxX + 1
                && y >= minY && y < maxY + 1
                && z >= minZ && z < maxZ + 1;
    }

    public boolean activeAt(DayOfWeek today, int hour) {
        if (day != null && day != today) return false;
        return hour >= fromHour && hour < toHour;
    }

    public long volume() {
        return (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
    }
}
