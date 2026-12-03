///
///
///

import { Component, OnInit, OnDestroy } from '@angular/core';

import { EventService, IEventListener } from '../../service/event.service';


@Component({
    standalone: true,
    selector: 'loading-bar',
    templateUrl: './loading-bar.component.html',
    styleUrls: [],
    imports: []
})
export class LoadingBarComponent implements OnInit, IEventListener, OnDestroy {
  showIndicator = false;

  constructor(private service: EventService) { }

  ngOnInit(): void {
    this.service.registerListener(this);
  }
  
  ngOnDestroy(): void {
    this.service.deregisterListener(this);
  }
  
  start(): void {
    this.showIndicator = true;    
  }
  
  complete(): void {
    this.showIndicator = false;    
  }    
}
