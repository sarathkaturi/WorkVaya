import { Controller, Post, Get, ServiceUnavailableException } from '@nestjs/common';
@Controller('payments')
export class PaymentsController {
  @Get('status') status(){return {enabled:false,mode:'disabled',message:'Online payments are not enabled in Beta-1.'};}
  @Post('order') order(){throw new ServiceUnavailableException('Online payments are disabled. No payment has been collected.');}
  @Post('verify') verify(){throw new ServiceUnavailableException('Online payments are disabled. No payment has been verified.');}
}
