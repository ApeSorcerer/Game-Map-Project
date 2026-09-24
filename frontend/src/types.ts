//Define types for TypeScript
export type Player = {
    id: number;
    name: string;
};

export type Room = {
    roomCode: string;
    host: Player;
    players: Player[];
    settings: unknown | null;
}