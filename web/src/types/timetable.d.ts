import type { NamedEntity } from './generic';

type Teacher = NamedEntity;

type Subject = NamedEntity;

type Room = NamedEntity;

type Class = NamedEntity & {
	class_teacher: Teacher | null;
};

type Group = NamedEntity;

interface DayTime {
	time: string;
	seconds: number;
}

interface Lesson {
	start: DayTime;
	end: DayTime;
	is_last_room_lesson: boolean;
	teacher: Teacher | null;
	room: Room | null;
	subject: Subject | null;
	groups: Group[];
	cycles: string[];
}

interface Day {
	date: string;
	day_type: string;
	day_description: string;
	day_of_week: string;
	lessons: Lesson[][][];
}

interface Timetable {
	bakalari_online: boolean | null;
	days: Day[];
	earliest_start: DayTime | null;
	latest_end: DayTime | null;
	data_timestamp: string;
}

interface ClassTimetable extends Timetable {
	class: Class;
}

interface TeacherTimetable extends Timetable {
	teacher: Teacher;
}

interface RoomTimetable extends Timetable {
	room: Room;
}
