import { asPage, uniqueDoctors } from './api';
import { doctor, page } from './testUtils';

test('an answer that is not a page is an empty page, with no next one', () => {
  expect(asPage(undefined)).toEqual({ items: [], page: 0, size: 20, hasNext: false });
  expect(asPage({} as never).items).toEqual([]);
  expect(asPage({ items: 'x', hasNext: true } as never)).toMatchObject({
    items: [],
    hasNext: false,
  });
});

test('pages are joined without repeating a doctor who moved between them', () => {
  const pages = [page([doctor('a'), doctor('b')]), page([doctor('b'), doctor('c')])];
  expect(uniqueDoctors(pages).map((d) => d.id)).toEqual(['a', 'b', 'c']);
  expect(uniqueDoctors(undefined)).toEqual([]);
});
