export type Fetched<T> = T | 'loading';
export type FetchedFailable<T> = Fetched<T> | 'fail';

interface WithUuid {
	uuid: string;
}

interface NamedEntity extends WithUuid {
	name: string | null;
	abbreviation: string | null;
}
