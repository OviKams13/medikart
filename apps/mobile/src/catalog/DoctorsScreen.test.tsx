import { FlatList } from 'react-native';
import { act } from 'react-test-renderer';
import { errorBody, routedAdapter, type FakeReply } from '../api/testUtils';
import { byTestId, press, queryTestId, renderScreen, textOf } from '../auth/testUtils';
import type { RenderedScreen } from '../auth/testUtils';
import { changeLanguage, initI18n } from '../i18n';
import { fr } from '../i18n/fr';
import { DoctorsScreen, type DoctorsScreenProps } from './DoctorsScreen';
import { doctor, page, settle, SYMPTOMS } from './testUtils';

initI18n();

const navigate = jest.fn();
const goBack = jest.fn();
let rendered: RenderedScreen | undefined;

beforeEach(() => {
  navigate.mockClear();
  goBack.mockClear();
  jest.spyOn(console, 'warn').mockImplementation(() => undefined);
});
afterEach(async () => {
  await rendered?.unmount();
  rendered = undefined;
  jest.restoreAllMocks();
  await act(() => changeLanguage('fr'));
});

type Reply = (params: Record<string, unknown>) => FakeReply;

async function show(
  reply: Reply = () => ({ data: page([doctor('a'), doctor('b'), doctor('c')]) }),
  params?: { symptomCode?: string },
) {
  const adapter = routedAdapter((request) =>
    request.url === '/symptoms' ? { data: SYMPTOMS } : reply(request.params),
  );
  const navigation = { navigate, goBack } as unknown as DoctorsScreenProps['navigation'];
  const route = { key: 'Doctors', name: 'Doctors', params } as DoctorsScreenProps['route'];
  rendered = await renderScreen(<DoctorsScreen navigation={navigation} route={route} />, {
    adapter,
  });
  await settle(rendered);
  const listCalls = () => adapter.calls.filter((call) => call.url === '/doctors');
  return { tree: rendered.tree, listCalls };
}

const reachEnd = async () => {
  await act(async () => rendered!.tree.root.findByType(FlatList).props.onEndReached());
  await settle(rendered!);
};

describe('DoctorsScreen (6.12, EF-11, D1.1-16)', () => {
  test('"Doctors" title, back arrow and a grid of 2 columns of 20 per page', async () => {
    const { tree, listCalls } = await show();
    expect(textOf(tree)).toContain(fr.screens.doctors);
    expect(tree.root.findByType(FlatList).props.numColumns).toBe(2);
    expect(listCalls()[0].params).toEqual({ symptom: undefined, page: 0, size: 20 });
    await press(byTestId(tree, 'doctors-back'));
    expect(goBack).toHaveBeenCalled();
    await press(byTestId(tree, 'doctor-card-c'));
    expect(navigate).toHaveBeenCalledWith('DoctorProfile', { doctorId: 'c' });
  });

  test('the filter chosen on the home screen is applied, visible and changeable', async () => {
    const { tree, listCalls } = await show(undefined, { symptomCode: 'COUGH' });
    expect(byTestId(tree, 'chip-COUGH').props.accessibilityState.selected).toBe(true);
    expect(listCalls()[0].params).toMatchObject({ symptom: 'COUGH' });

    await press(byTestId(tree, 'chip-all'));
    await settle(rendered!);
    expect(listCalls().at(-1)?.params).toMatchObject({ symptom: undefined, page: 0 });
    expect(byTestId(tree, 'chip-all').props.accessibilityState.selected).toBe(true);
  });

  test('loads the following pages until there is no more', async () => {
    const { tree, listCalls } = await show((params) => ({
      data:
        params.page === 0
          ? page([doctor('a'), doctor('b')], { hasNext: true })
          : page([doctor('b'), doctor('c')], { page: 1 }),
    }));
    await reachEnd();
    expect(listCalls().map((call) => call.params.page)).toEqual([0, 1]);
    expect(tree.root.findByType(FlatList).props.data.map((d: { id: string }) => d.id)).toEqual([
      'a',
      'b',
      'c',
    ]);
    await reachEnd();
    expect(listCalls()).toHaveLength(2);
  });

  test('a failed next page keeps the doctors shown and offers a retry', async () => {
    let fail = true;
    const { tree } = await show((params) => {
      if (params.page === 0) return { data: page([doctor('a')], { hasNext: true }) };
      return fail
        ? { status: 422, data: errorBody('VALIDATION_ERROR') }
        : { data: page([doctor('b')], { page: 1 }) };
    });
    await reachEnd();
    expect(byTestId(tree, 'doctor-card-a')).toBeDefined();
    expect(byTestId(tree, 'doctors-more-error')).toBeDefined();
    fail = false;
    await press(byTestId(tree, 'retry'));
    await settle(rendered!);
    expect(byTestId(tree, 'doctor-card-b')).toBeDefined();
    expect(queryTestId(tree, 'doctors-more-error')).toBeUndefined();
  });

  test('empty and error states', async () => {
    const empty = await show(() => ({ data: page([]) }));
    expect(textOf(empty.tree)).toContain(fr.catalog.noDoctors);
    await rendered!.unmount();

    const failed = await show(() => ({ status: 422, data: errorBody('VALIDATION_ERROR') }));
    expect(byTestId(failed.tree, 'doctors-error')).toBeDefined();
  });
});
