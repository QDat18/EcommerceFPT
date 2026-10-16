import { create } from 'zustand';
interface UiState { collapsed: boolean; toggleSidebar: () => void; }
export const useUiStore = create<UiState>((set) => ({
  collapsed: false, toggleSidebar: () => set((state) => ({ collapsed: !state.collapsed })),
}));
