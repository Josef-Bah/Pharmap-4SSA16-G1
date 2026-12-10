import { Component, input } from '@angular/core';
import { PrescriptionStatus, STATUS_LABELS } from './models';

@Component({
  selector: 'app-status-badge',
  template: `<span class="badge" [class]="'badge badge-' + status().toLowerCase()">{{ labels[status()] }}</span>`,
})
export class StatusBadge {
  readonly status = input.required<PrescriptionStatus>();
  protected readonly labels = STATUS_LABELS;
}
