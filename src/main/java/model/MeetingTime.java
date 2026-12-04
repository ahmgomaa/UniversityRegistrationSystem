package model;

import java.time.DayOfWeek;
import java.time.LocalTime;

public class MeetingTime {
// (DayOfWeek,LocalTime) are design time and Immutable Object.DayOfWeek is an Enum Object==>(فيه ايام الاسبوع من الاخر )
    // LocalTime startTime=LocalTime.of(12,30) ==>12:30 AM
    // LocalTime endtTime=LocalTime.parse("12:30") ==>12:30 AM
    //important method ==>(1.isBefore() ,2.isAfter())


    private final DayOfWeek day;
    private final LocalTime startTime;
    private final LocalTime endTime;
    private final String room;

    public MeetingTime(DayOfWeek day, LocalTime startTime, LocalTime endTime, String room) {
        if (day == null || startTime == null || endTime == null) {
            throw new IllegalArgumentException("Day and times must not be null");
        }
        if (!startTime.isBefore(endTime)) {
            throw new IllegalArgumentException("Meeting start time must be before end time");
        }
        if (room == null || room.trim().isEmpty()) {
            throw new IllegalArgumentException("Room must not be empty");
        }
        this.day = day;
        this.startTime = startTime;
        this.endTime = endTime;
        this.room = room.trim();
    }

    public boolean conflictsWith(MeetingTime other) {
        if (other == null) {
            throw new IllegalArgumentException("Meeting time cannot be null");
        }
        return day == other.day
                && startTime.isBefore(other.endTime)
                && other.startTime.isBefore(endTime);
    }

    public DayOfWeek getDay() {
        return day;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public String getRoom() {
        return room;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj instanceof MeetingTime) {
            MeetingTime other = (MeetingTime) obj;
            return day == other.day
                    && startTime.equals(other.startTime)
                    && endTime.equals(other.endTime)
                    && room.equals(other.room);
        }
        return false;
    }
    @Override
    public String toString() {
        return day + " " + startTime + "-" + endTime + " Room: " + room;
    }
}
