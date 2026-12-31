import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, numberAttribute, OnInit, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { errorMessage, PharmacyApi } from './pharmacy.api';

@Component({
  selector: 'app-pharmacy-form',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './pharmacy-form.html',
  styles: `.fields { display: grid; grid-template-columns: repeat(auto-fit, minmax(240px, 1fr)); gap: 16px; margin-bottom: 20px; }`,
})
export class PharmacyForm implements OnInit {
  /** Paramètre de route ; absent (NaN) en création. */
  readonly id = input(NaN, { transform: numberAttribute });

  private readonly api = inject(PharmacyApi);
  private readonly router = inject(Router);

  protected readonly error = signal('');
  protected readonly saving = signal(false);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(150)]],
    address: ['', Validators.required],
    city: ['', Validators.required],
    latitude: [36.8, [Validators.required, Validators.min(-90), Validators.max(90)]],
    longitude: [10.18, [Validators.required, Validators.min(-180), Validators.max(180)]],
    phone: ['', Validators.pattern(/^\+?[0-9 ]{8,15}$/)],
    licenseNumber: ['', Validators.required],
  });

  protected get editing(): boolean {
    return !Number.isNaN(this.id());
  }

  ngOnInit(): void {
    if (this.editing) {
      this.api.get(this.id()).subscribe({
        next: (p) => this.form.patchValue({ ...p, phone: p.phone ?? '' }),
        error: (e: HttpErrorResponse) => this.error.set(errorMessage(e)),
      });
    }
  }

  protected save(): void {
    const value = this.form.getRawValue();
    const body = { ...value, phone: value.phone || null };
    this.saving.set(true);
    this.error.set('');
    (this.editing ? this.api.update(this.id(), body) : this.api.create(body)).subscribe({
      next: (saved) => this.router.navigate(['/pharmacies', saved.id]),
      error: (e: HttpErrorResponse) => {
        this.error.set(errorMessage(e));
        this.saving.set(false);
      },
    });
  }
}
