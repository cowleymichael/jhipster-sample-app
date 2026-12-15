import { ChangeDetectionStrategy, Component } from '@angular/core';

@Component({
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
  selector: 'jhi-footer',
  templateUrl: './footer.component.html',
})
export class FooterComponent {}
