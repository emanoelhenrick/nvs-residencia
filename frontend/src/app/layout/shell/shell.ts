import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { RulesStore } from '../../core/rules/rules.store';
import { UiService } from '../../core/ui/ui.service';
import { Header } from '../header/header';
import { SideBar } from '../side-bar/side-bar';

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, Header, SideBar],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  protected readonly ui = inject(UiService);

  constructor() {
    // Usuário já autenticado: busca prazos de SLA, matriz S × U e regra de surto configurados.
    inject(RulesStore).load();
  }
}
