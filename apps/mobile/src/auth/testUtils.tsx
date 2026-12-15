import type { AxiosAdapter } from 'axios';
import type { ReactElement } from 'react';
import { I18nextProvider } from 'react-i18next';
import { StyleSheet } from 'react-native';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { act, create, type ReactTestInstance, type ReactTestRenderer } from 'react-test-renderer';
import { fakeAdapter, type FakeReply } from '../api/testUtils';
import { AppProviders } from '../app/AppProviders';
import { createAppServices, type AppServices } from '../app/services';
import type { PersistedDeviceState } from '../app/store';
import { memoryStorage } from '../app/store/testStorage';
import { initI18n } from '../i18n';

/** Test helpers for the auth screens: the real providers with a fake network and memory storage. */
export type RenderedScreen = {
  tree: ReactTestRenderer;
  services: AppServices;
  /** What the device would keep across restarts. */
  storage: ReturnType<typeof memoryStorage>;
  unmount: () => Promise<void>;
};

export const NO_LEGAL_LINKS: FakeReply = {
  data: { minimumVersion: '0.0.1', legalLinks: {}, support: {} },
};

export async function renderScreen(
  element: ReactElement,
  options: { reply?: FakeReply; adapter?: AxiosAdapter; device?: PersistedDeviceState } = {},
): Promise<RenderedScreen> {
  const storage = memoryStorage(options.device);
  const services = createAppServices({
    adapter: options.adapter ?? fakeAdapter(options.reply ?? NO_LEGAL_LINKS),
    storage,
    queryRetryDelay: 0,
  });
  let tree!: ReactTestRenderer;
  await act(async () => {
    tree = create(
      <I18nextProvider i18n={initI18n()}>
        <SafeAreaProvider>
          <AppProviders services={services}>{element}</AppProviders>
        </SafeAreaProvider>
      </I18nextProvider>,
    );
  });
  const unmount = async () => {
    await act(async () => tree.unmount());
    services.queryClient.clear();
  };
  return { tree, services, storage, unmount };
}

/** The host element with this testID (a View, Text or TextInput), never the component above it. */
export function byTestId(tree: ReactTestRenderer, testID: string): ReactTestInstance {
  const found = tree.root.findAll(
    (node) => typeof node.type === 'string' && node.props.testID === testID,
  );
  if (found.length === 0) throw new Error(`No element with testID "${testID}"`);
  return found[0];
}

export function queryTestId(
  tree: ReactTestRenderer,
  testID: string,
): ReactTestInstance | undefined {
  return tree.root.findAll(
    (node) => typeof node.type === 'string' && node.props.testID === testID,
  )[0];
}

/**
 * Presses an element like a finger would: finds the pressable at or above this host element and
 * calls its `onPress`, unless it is disabled (a disabled Pressable ignores touches).
 */
export const press = (node: ReactTestInstance) =>
  act(async () => {
    let current: ReactTestInstance | null = node;
    while (current && typeof current.props.onPress !== 'function') current = current.parent;
    if (!current || current.props.disabled === true) return;
    current.props.onPress();
  });

/** The flattened style of a host element (Pressable gives a plain object after it resolved it). */
export function styleOf(node: ReactTestInstance): Record<string, unknown> {
  const style = node.props.style;
  return StyleSheet.flatten(typeof style === 'function' ? style({ pressed: false }) : style) ?? {};
}

/** All the text of the screen, as one string. */
export function textOf(tree: ReactTestRenderer): string {
  const parts: string[] = [];
  const walk = (node: unknown) => {
    if (typeof node === 'string') parts.push(node);
    else if (node && typeof node === 'object') {
      const element = node as { children?: unknown[] };
      element.children?.forEach(walk);
    }
  };
  const json = tree.toJSON();
  (Array.isArray(json) ? json : [json]).forEach(walk);
  return parts.join(' ');
}
