import type { NamedEntity } from './generic';

export interface User extends NamedEntity {
	email?: string;
	profile_picture_url?: string;
}
