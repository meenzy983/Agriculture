import { computed, ref } from 'vue';

const STORAGE_KEY = 'greenhouse-ui-mode';
const MODES = new Set(['classic', 'command']);

function readInitialMode() {
  try {
    const saved = localStorage.getItem(STORAGE_KEY);
    return MODES.has(saved) ? saved : 'command';
  } catch (error) {
    return 'command';
  }
}

const uiMode = ref(readInitialMode());

function persistMode(mode) {
  try {
    localStorage.setItem(STORAGE_KEY, mode);
  } catch (error) {
    // Ignore storage failures so the UI can still switch during this session.
  }
}

export function useUiMode() {
  const isCommandMode = computed(() => uiMode.value === 'command');

  function setUiMode(mode) {
    const nextMode = MODES.has(mode) ? mode : 'command';
    uiMode.value = nextMode;
    persistMode(nextMode);
  }

  function toggleUiMode() {
    setUiMode(uiMode.value === 'command' ? 'classic' : 'command');
  }

  return {
    uiMode,
    isCommandMode,
    setUiMode,
    toggleUiMode,
  };
}
