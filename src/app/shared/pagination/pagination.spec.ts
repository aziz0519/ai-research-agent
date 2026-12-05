import { TestBed } from '@angular/core/testing';
import { Pagination } from './pagination';

describe('Pagination', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [Pagination],
    });
  });

  it('renders the visible range and disables previous on the first page', () => {
    const fixture = TestBed.createComponent(Pagination);
    fixture.componentRef.setInput('page', 0);
    fixture.componentRef.setInput('size', 20);
    fixture.componentRef.setInput('totalElements', 23);
    fixture.componentRef.setInput('totalPages', 2);
    fixture.detectChanges();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('1-20 of 23');
    expect(text).toContain('Page 1 of 2');
    const buttons = fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>;
    expect(buttons[0].disabled).toBe(true);
    expect(buttons[1].disabled).toBe(false);
  });

  it('emits the next page and disables next on the last page', () => {
    const fixture = TestBed.createComponent(Pagination);
    fixture.componentRef.setInput('page', 0);
    fixture.componentRef.setInput('size', 20);
    fixture.componentRef.setInput('totalElements', 23);
    fixture.componentRef.setInput('totalPages', 2);
    fixture.detectChanges();
    const emitted: number[] = [];
    fixture.componentInstance.pageChange.subscribe((page) => emitted.push(page));
    const buttons = fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>;
    buttons[1].click();
    expect(emitted).toEqual([1]);

    fixture.componentRef.setInput('page', 1);
    fixture.detectChanges();
    const lastPageButtons = fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>;
    expect(lastPageButtons[1].disabled).toBe(true);
  });

  it('renders 0 of 0 for an empty result', () => {
    const fixture = TestBed.createComponent(Pagination);
    fixture.componentRef.setInput('page', 0);
    fixture.componentRef.setInput('size', 20);
    fixture.componentRef.setInput('totalElements', 0);
    fixture.componentRef.setInput('totalPages', 0);
    fixture.detectChanges();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('0 of 0');
    expect(text).toContain('Page 1 of 1');
  });
});