import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ToastService } from '../../../core/ui/toast.service';
import { AuthService } from '../../../services/auth.service';
import { Callout } from '../../../shared/callout/callout';
import { errorMessage } from '../../../utils/http';
import { AuthLayout } from '../auth-layout/auth-layout';

const sameAsPassword = (group: AbstractControl): ValidationErrors | null =>
  group.get('password')?.value === group.get('confirm')?.value ? null : { mismatch: true };

/** Destino do link enviado em "Recuperar senha": /reset-password?token=... */
@Component({
  selector: 'app-reset-password',
  imports: [ReactiveFormsModule, RouterLink, AuthLayout, Callout],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './reset-password.html',
})
export class ResetPassword {
  private readonly _formBuilder = inject(FormBuilder);
  private readonly _authService = inject(AuthService);
  private readonly _toastService = inject(ToastService);
  private readonly _router = inject(Router);

  protected readonly token = inject(ActivatedRoute).snapshot.queryParamMap.get('token') ?? '';
  protected readonly loading = signal(false);
  protected readonly submitted = signal(false);
  protected readonly error = signal('');

  protected readonly form = this._formBuilder.nonNullable.group(
    {
      password: ['', [Validators.required, Validators.minLength(6), Validators.maxLength(72)]],
      confirm: ['', Validators.required],
    },
    { validators: sameAsPassword },
  );

  protected submit(): void {
    this.submitted.set(true);
    if (!this.token || this.form.invalid || this.loading()) return;

    this.loading.set(true);
    this.error.set('');
    this._authService.resetPassword(this.token, this.form.getRawValue().password).subscribe({
      next: () => {
        this.loading.set(false);
        this._toastService.show('Senha redefinida. Entre com a nova senha.');
        this._router.navigateByUrl('/login');
      },
      error: (err) => {
        this.loading.set(false);
        this.error.set(errorMessage(err, 'Link inválido ou expirado. Solicite uma nova recuperação.'));
      },
    });
  }
}
