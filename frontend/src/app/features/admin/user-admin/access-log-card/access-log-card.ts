import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { IAccessLog } from '../../../../models';
import { fmtDateTime } from '../../../../utils/dates';
import { ROLE_LABEL } from '../../../../constants/role.constants';

@Component({
  selector: 'app-access-log-card',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './access-log-card.html',
  styleUrl: './access-log-card.scss',
})
export class AccessLogCard {
  readonly log = input<IAccessLog | null>(null);
  protected readonly stamp = fmtDateTime;

  private readonly rolePattern = new RegExp(
    `\\b(${Object.keys(ROLE_LABEL).join('|')})(?:/([^\\s.,;]+))?`,
    'g',
  );

  private formatRoles(text: string): string {
    return text.replace(
      this.rolePattern,
      (_, role: string, status?: string) => {
        const label = ROLE_LABEL[role as keyof typeof ROLE_LABEL] ?? role;
        return status ? `${label} (${status})` : label;
      },
    );
  }

  protected readonly formattedBy = computed(() => {
    const author = this.log()?.by?.trim() ?? '';
    return this.formatRoles(author);
  });

  protected readonly initials = computed(() => {
    const author = this.formattedBy();
    if (!author) return '?';
    return author
      .split(/\s+/)
      .slice(0, 2)
      .map((part) => part[0]?.toUpperCase() ?? '')
      .join('');
  });

  protected readonly parsedText = computed(() => {
    const raw = this.formatRoles(this.log()?.text?.trim() ?? '');
    const match = raw.match(/^(.*?)(?:\.\s*|\n+)(Justificativa:\s*.*)$/i);
    if (match) {
      return {
        change: match[1].trim(),
        justification: match[2].trim(),
      };
    }
    return { change: raw, justification: '' };
  });
}