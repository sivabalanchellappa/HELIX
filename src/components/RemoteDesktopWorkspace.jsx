import React from 'react';
import FreefallBridge from './FreefallBridge';
import './MobiusControl.css';
import './RemoteDesktopWorkspace.css';

export default function RemoteDesktopWorkspace({notify=()=>{}}){
 return <section className="page-content remote-desktop-workspace">
  <header className="remote-desktop-heading">
   <span>AGENTX / CONNECTED TOOLS</span>
   <h1>Remote Desktop</h1>
   <p>Connect to your authorised HELIX desktop, inspect its screen, preview a task and stop the session when needed.</p>
  </header>
  <FreefallBridge notify={notify}/>
 </section>;
}
